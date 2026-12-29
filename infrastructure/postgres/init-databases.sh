#!/bin/bash
set -euo pipefail

create_db_and_user() {
    local db_name="$1"
    local db_user="$2"
    local db_pass="$3"

    echo "Initializing database '$db_name' with owner '$db_user'..."
    psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-EOSQL
        DO \$\$
        BEGIN
            IF NOT EXISTS (SELECT FROM pg_catalog.pg_roles WHERE rolname = '${db_user}') THEN
                CREATE ROLE ${db_user} WITH LOGIN PASSWORD '${db_pass}';
            END IF;
        END
        \$\$;

        SELECT 'CREATE DATABASE ${db_name} OWNER ${db_user}'
        WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = '${db_name}')\gexec

        GRANT ALL PRIVILEGES ON DATABASE ${db_name} TO ${db_user};
EOSQL
}

create_db_and_user "auth_db"         "${AUTH_DB_USER}"         "${AUTH_DB_PASSWORD}"
create_db_and_user "customer_db"     "${CUSTOMER_DB_USER}"     "${CUSTOMER_DB_PASSWORD}"
create_db_and_user "product_db"      "${PRODUCT_DB_USER}"      "${PRODUCT_DB_PASSWORD}"
create_db_and_user "inventory_db"    "${INVENTORY_DB_USER}"    "${INVENTORY_DB_PASSWORD}"
create_db_and_user "order_db"        "${ORDER_DB_USER}"        "${ORDER_DB_PASSWORD}"
create_db_and_user "delivery_db"     "${DELIVERY_DB_USER}"     "${DELIVERY_DB_PASSWORD}"
create_db_and_user "notification_db" "${NOTIFICATION_DB_USER}" "${NOTIFICATION_DB_PASSWORD}"

echo "All 7 e-commerce databases initialized successfully."
