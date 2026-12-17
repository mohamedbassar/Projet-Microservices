# Deploys the Kong Data Plane to Azure Container Apps (public entry point).
# Reads the Konnect data plane certificate from kong/certs/ (git-ignored) and passes it
# as Azure secrets through a temporary YAML file (multi-line PEM values cannot be passed
# safely on the az command line). The temporary file is deleted afterwards.
#
# Run from the repo root:
#   powershell -ExecutionPolicy Bypass -File kong\deploy-kong-azure.ps1
param(
  [string]$Acr = "acrordersys79760",
  [string]$ResourceGroup = "rg-ordersystem",
  [string]$Environment = "env-ordersystem",
  [string]$Location = "spaincentral",
  [string]$KonnectPrefix = "f0fd9110cf.eu"
)
$ErrorActionPreference = "Stop"

function Get-IndentedPem([string]$path) {
  if (-not (Test-Path $path)) { throw "Missing file: $path" }
  ((Get-Content $path) | Where-Object { $_.Trim() -ne "" } | ForEach-Object { "          " + $_.Trim() }) -join "`n"
}

$cert = Get-IndentedPem (Join-Path $PSScriptRoot "certs\tls.crt")
$key  = Get-IndentedPem (Join-Path $PSScriptRoot "certs\tls.key")
$acrPass = az acr credential show -n $Acr --query "passwords[0].value" -o tsv
$envId   = az containerapp env show -g $ResourceGroup -n $Environment --query id -o tsv
if (-not $acrPass -or -not $envId) { throw "Could not read ACR credentials or environment id" }

$yaml = @"
location: $Location
name: kong
resourceGroup: $ResourceGroup
type: Microsoft.App/containerApps
properties:
  environmentId: $envId
  workloadProfileName: Consumption
  configuration:
    activeRevisionsMode: Single
    ingress:
      external: true
      targetPort: 8000
      transport: auto
      allowInsecure: false
    registries:
      - server: $Acr.azurecr.io
        username: $Acr
        passwordSecretRef: acr-pass
    secrets:
      - name: acr-pass
        value: "$acrPass"
      - name: kong-cert
        value: |
$cert
      - name: kong-key
        value: |
$key
  template:
    containers:
      - name: kong
        image: $Acr.azurecr.io/kong-gateway:3.16
        resources:
          cpu: 1.0
          memory: 2Gi
        env:
          - { name: KONG_ROLE, value: data_plane }
          - { name: KONG_DATABASE, value: "off" }
          - { name: KONG_VITALS, value: "off" }
          - { name: KONG_KONNECT_MODE, value: "on" }
          - { name: KONG_CLUSTER_MTLS, value: pki }
          - { name: KONG_CLUSTER_CONTROL_PLANE, value: "$KonnectPrefix.cp.konghq.com:443" }
          - { name: KONG_CLUSTER_SERVER_NAME, value: "$KonnectPrefix.cp.konghq.com" }
          - { name: KONG_CLUSTER_TELEMETRY_ENDPOINT, value: "$KonnectPrefix.tp.konghq.com:443" }
          - { name: KONG_CLUSTER_TELEMETRY_SERVER_NAME, value: "$KonnectPrefix.tp.konghq.com" }
          - { name: KONG_CLUSTER_CERT, secretRef: kong-cert }
          - { name: KONG_CLUSTER_CERT_KEY, secretRef: kong-key }
          - { name: KONG_LUA_SSL_TRUSTED_CERTIFICATE, value: system }
          - { name: KONG_ROUTER_FLAVOR, value: expressions }
    scale:
      minReplicas: 1
      maxReplicas: 1
"@

$tmp = Join-Path $env:TEMP "kong-aca.yaml"
Set-Content -Path $tmp -Value $yaml -Encoding ASCII
try {
  az containerapp create -g $ResourceGroup -n kong --yaml $tmp -o none
} finally {
  Remove-Item $tmp -Force -ErrorAction SilentlyContinue
}
Write-Host "Kong public URL:"
az containerapp show -g $ResourceGroup -n kong --query properties.configuration.ingress.fqdn -o tsv
