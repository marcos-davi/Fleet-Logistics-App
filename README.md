# Fleet & Logistics App

Aplicación de logística con backend Java 17 y una interfaz React. Las operaciones de gestión se realizan desde React; Java expone la API y aplica las reglas de negocio.

## Requisitos

- Java 17 o superior
- Maven
- Node.js y npm
- SQLite se utiliza localmente y se administra automáticamente mediante JDBC.

## Arrancar la aplicación

Abre dos terminales en la carpeta `Fleet-Logistics-App`.

### Terminal 1: API Java

```bash
mvn -q exec:java -Dexec.mainClass=level3.exercise3.LogisticsApiMain
```

Deja esta terminal abierta. La API queda disponible en `http://localhost:8080`.

### Terminal 2: interfaz React

```bash
cd frontend
npm install
npm run dev
```

Abre `http://localhost:5173`. Desde la interfaz puedes:

- Registrar y eliminar conductores.
- Asignar y retirar envíos.
- Consultar los envíos, sus costes y los días estimados de entrega.

El panel permite crear paquetes estándar, sobres exprés, carga refrigerada, palés pesados y transporte de vehículos.

## Puertos alternativos

Si los puertos `8080` o `5173` ya están ocupados, configura ambos servicios para que coincidan:

```bash
# Terminal 1
LOGISTICS_API_PORT=8081 mvn -q exec:java -Dexec.mainClass=level3.exercise3.LogisticsApiMain

# Terminal 2
cd frontend
LOGISTICS_API_TARGET=http://127.0.0.1:8081 npm run dev -- --host 127.0.0.1 --port 5174
```

En ese caso abre `http://127.0.0.1:5174`.

## Pruebas y compilación

Desde la carpeta del proyecto:

```bash
mvn test
```

Para comprobar la compilación de React:

```bash
cd frontend
npm run build
```

## Persistencia SQLite

La API crea y actualiza la base de datos automáticamente en `data/fleet-logistics.db`. Conductores, envíos y sus detalles sobreviven al reinicio de Java. La carpeta `data/` se crea al iniciar y está excluida del control de versiones para no subir datos locales.

Para guardar la base de datos en otra ruta, configura `LOGISTICS_DB_PATH` al iniciar Java:

```bash
LOGISTICS_DB_PATH=/ruta/a/fleet-logistics.db mvn -q exec:java -Dexec.mainClass=level3.exercise3.LogisticsApiMain
```

El menú de consola original sigue disponible con `level3.exercise3.Main`; para usar la interfaz React inicia `level3.exercise3.LogisticsApiMain`.
