# Postgres image for Azure: creates the 5 databases on first start
# Build from the repo root:  docker build -f postgres/Dockerfile -t <acr>.azurecr.io/postgres:v1 .
FROM postgres:17
COPY init.sql /docker-entrypoint-initdb.d/init.sql
