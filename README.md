# Projet-Microservices

Système de gestion de commandes en microservices **Spring Boot**, exposé par une API Gateway **Kong (Konnect)** et déployé sur **Azure Container Apps**.

## Architecture

```
Client
  │ HTTPS
  ▼
Kong Data Plane ◄──── config ──── Kong Konnect (Control Plane, EU)
  │  cors · jwt · post-function (X-User-Id)
  ▼
user-service   order-service   stock-service   notification-service   payment-service
     │               │               │                  │                    │
     └───────────────┴──── PostgreSQL (1 base par service) ───────────────────┘
                     └──── RabbitMQ (événements commande / stock / paiement) ─┘
```

| Service | Port | Base | Route Kong | Token |
|---|---|---|---|---|
| user-service | 8084 | `users` | `POST /api/auth/login`, `POST /api/auth/register` | non |
| user-service | 8084 | `users` | `/api/auth/**`, `/api/users/**` | oui |
| order-service | 8081 | `orders` | `/api/orders/**` | oui |
| stock-service | 8082 | `stock` | `/api/products/**` | oui |
| notification-service | 8085 | `notifications` | `/api/notifications/**` | oui |
| payment-service | 8083 | `payments` | aucune (RabbitMQ uniquement) | — |

### Rôle de Kong

- **Routage** : `/api/<ressource>/**` → service correspondant ; le préfixe `/api` est retiré.
- **JWT** : vérifie le token HS256 émis par user-service (`iss = orders-system-user-service`, `exp` vérifié).
- **X-User-Id** : supprime la valeur envoyée par le client, puis la remplace par le `sub` du JWT. Les services font confiance à ce header : ils ne doivent donc jamais être accessibles sans passer par Kong.
- **CORS** : origine autorisée `http://localhost:3000`.

La configuration est déclarative : [`kong/kong.yaml`](kong/kong.yaml), appliquée avec **decK**.

## Structure

```
api-gateway/              ancienne gateway Spring Cloud (remplacée par Kong, conservée pour référence)
*-service/                microservices + Dockerfile (build multi-stage, JRE 21, non-root)
kong/kong.yaml            configuration Kong (services, routes, plugins, consumer)
kong/deploy-kong-azure.ps1  déploiement du Data Plane Kong sur Azure
kong/certs/               certificat du Data Plane (ignoré par Git)
postgres/Dockerfile       image Postgres + init.sql (5 bases) pour Azure
docker-compose.yml        environnement local complet
init.sql                  création des 5 bases
```

## Secrets — ne jamais committer

| Fichier / variable | Contenu |
|---|---|
| `.env` | secrets locaux (copie de `.env.example`) |
| `.env.azure` | mots de passe Postgres / RabbitMQ utilisés sur Azure |
| `kong/certs/tls.crt`, `tls.key` | certificat du Data Plane Konnect |
| `KONNECT_TOKEN` | token personnel Konnect (variable de session uniquement) |

Chaque membre utilise **son propre** token Konnect (*My Account → Personal access tokens*).
Une clé ou un token qui a fuité doit être révoqué puis régénéré.

---

## 1. Lancer en local

Prérequis : Docker Desktop.

```powershell
copy .env.example .env      # remplir les valeurs
# JWT_SECRET : Base64 d'au moins 32 octets
[Convert]::ToBase64String((1..32 | % { Get-Random -Max 256 }))

docker compose up -d --build
docker compose ps
```

Le premier build est long (dépendances Maven) ; les suivants utilisent le cache.

Pour utiliser Kong en local, placer le certificat du Data Plane dans `kong/certs/` (voir §2), puis :

```powershell
docker compose up -d kong
```

Point d'entrée local : `http://localhost:8000/api/...`

## 2. Kong Konnect

- Organisation Konnect en région **EU**, control plane **`ordersystem-cp`** (type *Self-managed / Hybrid*).
- Certificat du Data Plane : *ordersystem-cp → Data plane nodes → New Data Plane Node → Linux (Docker) → Generate certificate*. Copier le certificat dans `kong/certs/tls.crt` et la clé dans `kong/certs/tls.key`.

### Appliquer la configuration (decK via Docker)

```powershell
$env:KONNECT_TOKEN = "kpat_..."
$env:DECK_JWT_SECRET = ((Get-Content .env | Select-String '^JWT_SECRET=').ToString() -split '=',2)[1]

# URL des services — local :
$env:DECK_USER_SERVICE_URL = "http://user-service:8084"
$env:DECK_ORDER_SERVICE_URL = "http://order-service:8081"
$env:DECK_STOCK_SERVICE_URL = "http://stock-service:8082"
$env:DECK_NOTIFICATION_SERVICE_URL = "http://notification-service:8085"
# — ou Azure : http://user-service, http://order-service, http://stock-service, http://notification-service

docker run --rm -v "${PWD}:/files" -w /files `
  -e DECK_KONNECT_TOKEN=$env:KONNECT_TOKEN -e DECK_JWT_SECRET `
  -e DECK_USER_SERVICE_URL -e DECK_ORDER_SERVICE_URL -e DECK_STOCK_SERVICE_URL -e DECK_NOTIFICATION_SERVICE_URL `
  kong/deck gateway diff kong/kong.yaml `
  --konnect-control-plane-name ordersystem-cp --konnect-addr https://eu.api.konghq.com
# vérifier le diff, puis relancer avec "sync" à la place de "diff"
```

`DECK_JWT_SECRET` doit être identique au `JWT_SECRET` de user-service.
Konnect ne garde **qu'une** configuration : tous les Data Planes connectés (local et Azure) reçoivent les mêmes URL.

## 3. Déployer sur Azure

Abonnement Azure for Students : seules certaines régions sont autorisées (ici **Spain Central**).
L'erreur `RequestDisallowedByAzure` indique une région non autorisée.

```
rg-ordersystem (spaincentral)
├─ ACR acrordersys<nnnnn>           images des services, postgres, rabbitmq, kong
├─ vnet-ordersystem / snet-aca      VNet requis pour l'ingress TCP
└─ env-ordersystem (Container Apps)
   ├─ kong                 ingress HTTP EXTERNE (seul point d'entrée public)
   ├─ *-service            ingress HTTP interne (payment-service : aucun)
   ├─ postgres             ingress TCP interne 5432
   └─ rabbitmq             ingress TCP interne 5672
```

### 3.1 Préparation

```powershell
az login
az extension add --name containerapp --upgrade
az provider register --namespace Microsoft.App
az provider register --namespace Microsoft.OperationalInsights
az provider register --namespace Microsoft.ContainerRegistry
az group create -n rg-ordersystem -l spaincentral
```

### 3.2 Registry et images

```powershell
$ACR = "acrordersys<nnnnn>"         # nom unique
az acr create -g rg-ordersystem -n $ACR --sku Basic -l spaincentral
az acr login -n $ACR

docker compose build
foreach ($s in "user","order","stock","payment","notification") {
  docker tag "projet-microservices-$s-service" "$ACR.azurecr.io/$s-service:v1"
  docker push "$ACR.azurecr.io/$s-service:v1"
}
docker build -f postgres/Dockerfile -t "$ACR.azurecr.io/postgres:v1" .
docker push "$ACR.azurecr.io/postgres:v1"
docker tag rabbitmq:4-management "$ACR.azurecr.io/rabbitmq:4-management"
docker push "$ACR.azurecr.io/rabbitmq:4-management"
docker tag kong/kong-gateway:3.16 "$ACR.azurecr.io/kong-gateway:3.16"
docker push "$ACR.azurecr.io/kong-gateway:3.16"

az acr update -n $ACR --admin-enabled true
$ACR_PASS = az acr credential show -n $ACR --query "passwords[0].value" -o tsv
```

En cas d'erreur `no such host` au push : problème DNS local (`nslookup <acr>.azurecr.io 8.8.8.8`, puis `ipconfig /flushdns` ou DNS public).

### 3.3 Réseau et environnement

```powershell
az network vnet create -g rg-ordersystem -n vnet-ordersystem -l spaincentral --address-prefixes 10.0.0.0/16
az network vnet subnet create -g rg-ordersystem --vnet-name vnet-ordersystem -n snet-aca `
  --address-prefixes 10.0.0.0/23 --delegations Microsoft.App/environments
$SUBNET = az network vnet subnet show -g rg-ordersystem --vnet-name vnet-ordersystem -n snet-aca --query id -o tsv
az containerapp env create -g rg-ordersystem -n env-ordersystem -l spaincentral `
  --infrastructure-subnet-resource-id $SUBNET --enable-workload-profiles
```

### 3.4 Postgres et RabbitMQ

```powershell
$PG_PASS  = -join ((48..57)+(65..90)+(97..122) | Get-Random -Count 24 | % {[char]$_})
$RMQ_USER = "ordersys"
$RMQ_PASS = -join ((48..57)+(65..90)+(97..122) | Get-Random -Count 24 | % {[char]$_})
"PG_PASS=$PG_PASS`nRMQ_USER=$RMQ_USER`nRMQ_PASS=$RMQ_PASS" | Set-Content .env.azure

az containerapp create -g rg-ordersystem -n postgres --environment env-ordersystem `
  --image "$ACR.azurecr.io/postgres:v1" --registry-server "$ACR.azurecr.io" --registry-username $ACR --registry-password $ACR_PASS `
  --ingress internal --transport tcp --target-port 5432 --exposed-port 5432 `
  --cpu 0.5 --memory 1.0Gi --min-replicas 1 --max-replicas 1 `
  --secrets pg-pass=$PG_PASS --env-vars POSTGRES_PASSWORD=secretref:pg-pass -o none

az containerapp create -g rg-ordersystem -n rabbitmq --environment env-ordersystem `
  --image "$ACR.azurecr.io/rabbitmq:4-management" --registry-server "$ACR.azurecr.io" --registry-username $ACR --registry-password $ACR_PASS `
  --ingress internal --transport tcp --target-port 5672 --exposed-port 5672 `
  --cpu 0.5 --memory 1.0Gi --min-replicas 1 --max-replicas 1 `
  --secrets rmq-pass=$RMQ_PASS --env-vars RABBITMQ_DEFAULT_USER=$RMQ_USER RABBITMQ_DEFAULT_PASS=secretref:rmq-pass -o none
```

### 3.5 Microservices

```powershell
$JWT = ((Get-Content .env | Select-String '^JWT_SECRET=').ToString() -split '=',2)[1]
$apps = @(
  @{n="user-service";         p=8084; db="users"},
  @{n="order-service";        p=8081; db="orders"},
  @{n="stock-service";        p=8082; db="stock"},
  @{n="notification-service"; p=8085; db="notifications"},
  @{n="payment-service";      p=$null; db="payments"}
)
foreach ($a in $apps) {
  $ing = if ($a.p) { @("--ingress","internal","--target-port","$($a.p)") } else { @() }
  az containerapp create -g rg-ordersystem -n $a.n --environment env-ordersystem `
    --image "$ACR.azurecr.io/$($a.n):v1" --registry-server "$ACR.azurecr.io" --registry-username $ACR --registry-password $ACR_PASS `
    @ing --cpu 0.5 --memory 1.0Gi --min-replicas 1 --max-replicas 1 `
    --secrets pg-pass=$PG_PASS rmq-pass=$RMQ_PASS jwt-secret=$JWT `
    --env-vars "SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/$($a.db)" SPRING_DATASOURCE_USERNAME=postgres POSTGRES_PASSWORD=secretref:pg-pass `
               SPRING_RABBITMQ_HOST=rabbitmq SPRING_RABBITMQ_PORT=5672 RABBITMQ_USER=$RMQ_USER RABBITMQ_PASSWORD=secretref:rmq-pass JWT_SECRET=secretref:jwt-secret `
    -o none
}
```

`ResourceNotFound` juste après un `create` est souvent un faux négatif : vérifier avec `az containerapp show`.

### 3.6 Kong sur Azure

```powershell
powershell -ExecutionPolicy Bypass -File kong\deploy-kong-azure.ps1 -Acr $ACR
```

Puis appliquer la configuration Kong avec les **URL Azure** (§2). Le script affiche l'URL publique de Kong.

### 3.7 Vérifier

```powershell
az containerapp list -g rg-ordersystem --query "[].{app:name, etat:properties.provisioningState, running:properties.runningStatus}" -o table
az containerapp logs show -g rg-ordersystem -n order-service --tail 300 | Select-String "Started \w+Application|APPLICATION FAILED"
```

## 4. Tester

```powershell
$base = "https://<url-kong>/api"     # ou http://localhost:8000/api

Invoke-RestMethod -Method Post "$base/auth/register" -ContentType "application/json" `
  -Body '{"firstName":"Test","lastName":"User","email":"test@test.com","password":"Test1234!"}'
$r = Invoke-RestMethod -Method Post "$base/auth/login" -ContentType "application/json" `
  -Body '{"email":"test@test.com","password":"Test1234!"}'
$h = @{ Authorization = "Bearer $($r.accessToken)" }

Invoke-RestMethod "$base/users/me" -Headers $h            # profil
Invoke-RestMethod "$base/notifications" -Headers $h       # X-User-Id injecté par Kong
try { Invoke-RestMethod "$base/notifications" } catch { $_.Exception.Response.StatusCode.value__ }   # 401
```

## 5. Arrêter / supprimer (crédit Azure)

```powershell
# Pause (Postgres perd ses données : base en conteneur, sans volume persistant)
foreach ($a in az containerapp list -g rg-ordersystem --query "[].name" -o tsv) {
  az containerapp update -g rg-ordersystem -n $a --min-replicas 0 -o none
}

# Suppression complète
az group delete -n rg-ordersystem --yes
```

## Limites connues

- PostgreSQL et RabbitMQ tournent en conteneurs sans stockage persistant (choix de démo, coût minimal).
- Une seule configuration Konnect partagée entre l'environnement local et Azure.
- Images taguées `v1` à la main ; pas encore de pipeline CI/CD.
