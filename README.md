# valeerp-commercial

Servicio comercial de ValeERP: terceros, ventas, cobranza, contabilidad, tesorería y operaciones.

## Requisitos

- Java 17
- PostgreSQL con la base `valeerp_sales_db`
- valeerp-identity disponible en el primer arranque para obtener la compañía por defecto

## Migraciones de esquema con Flyway

Las migraciones viven en `src/main/resources/db/migration` y se aplican automáticamente al arrancar.
Hibernate usa `spring.jpa.hibernate.ddl-auto=validate`, así que solo comprueba que el esquema coincide con las entidades.

| Versión | Contenido |
| --- | --- |
| V1 | Terceros y clientes |
| V2 | Ventas, cobranza y tienda |
| V3 | Contabilidad, tesorería y cuentas por pagar |
| V4 | POS, CRM, despacho, pedidos, mesa de ayuda y proyectos |
| V5 | Auditoría, outbox, idempotencia, colaboración y compañía |
| V6 | Adopción idempotente de bases existentes |
| V7 | Normalización de tipos, restricciones e índices |
| V8 | Sucursal y almacén de despacho del pedido de venta |
| V9 | Impuesto incluido en el precio de las cotizaciones en borrador |

### Base nueva

Crea una base vacía y arranca el servicio. Flyway ejecuta todas las migraciones desde V1.

### Base existente creada con `ddl-auto=update`

1. Haz una copia de seguridad: `pg_dump -Fc valeerp_sales_db > valeerp_sales_db.dump`.
2. Arranca el servicio contra esa base.
3. Con `spring.flyway.baseline-on-migrate=true` y `baseline-version=5`, Flyway marca la base como V5 y aplica V6 y V7.
4. Después, el servicio asigna la compañía por defecto de identidad a las filas que no tienen `company_id`.
5. Revisa el resultado en la tabla `flyway_schema_history`.

### Cambios futuros

1. Modifica la entidad.
2. Añade la siguiente versión, por ejemplo `V10__descripcion.sql`, con el cambio de esquema.
3. No edites migraciones ya aplicadas.
4. Ejecuta `./mvnw test` para validar el esquema contra Hibernate.

## Pruebas

`./mvnw test`

Las pruebas de integración usan el perfil `test` y un esquema aislado `commercial_test` en PostgreSQL.
La conexión se puede cambiar con `TEST_DB_URL`, `TEST_DB_USERNAME` y `TEST_DB_PASSWORD`.
Identidad e inventario se simulan. Las pruebas de arquitectura usan ArchUnit.
