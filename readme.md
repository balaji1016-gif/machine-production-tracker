# Machine Production Tracker — Complete Setup & Run Guide

Full-stack **Machine Production Tracker** web application for tracking hourly machine production and rejection quantities (`IMM-01`–`IMM-03`), built with a **Java 17** backend (`project MPT` on `http://localhost:8080`), **DynamoDB Local** (`http://localhost:8000`), and an **Angular 11** frontend (`frontend` on `http://localhost:4200`).

---

## Step 1: Install Java 17 (JDK)
1. Download and install **Java 17 (LTS)** (Eclipse Temurin / OpenJDK 17 or Oracle JDK 17) on Windows.
2. Add the JDK `bin` folder to your system `PATH` if it is not added automatically.
3. Open a new Command Prompt (`cmd.exe`) and verify the installation:
   ```bat
   java -version
   javac -version
   ```
4. Confirm both commands report version `17.x.x`.

## Step 2: Download & Extract DynamoDB Local
1. Download the **DynamoDB Local** archive from AWS documentation.
2. Extract it to a dedicated local folder such as `C:\dynamodb_local`.
3. Verify that `DynamoDBLocal.jar` and the `DynamoDBLocal_lib` folder exist inside `C:\dynamodb_local`.

## Step 3: Install Node.js & npm
1. Download and install **Node.js** on Windows (which installs `npm` alongside `node`).
2. Open a fresh Command Prompt (`cmd.exe`) and verify the versions:
   ```bat
   node -v
   npm -v
   ```
3. Note the Node.js 20+ (including Node 24) compatibility details for Angular 11:
   * Angular 11 uses Webpack 4, which requires setting `NODE_OPTIONS=--openssl-legacy-provider` in your `cmd.exe` session before running `npm start` or `npx ng ...`.
   * Angular 11's `postcss-loader` can fail with `ERR_PACKAGE_PATH_NOT_EXPORTED` on newer `postcss` versions; `postcss@8.4.31` is included in `frontend/package.json` (`devDependencies`) and will be installed when you run `npm install --legacy-peer-deps`.

## Step 4: Clone or Extract the Repository
1. Clone or extract the repository onto your machine so you have both project folders:
   * `project MPT/` (Java 17 backend and tests)
   * `frontend/` (Angular 11 frontend)
2. Ensure `.gitignore` ignores `frontend/node_modules`, `frontend/dist`, and local IDE/build artifacts so heavy or machine-specific files are not pushed to GitHub.

## Step 5: Run DynamoDB Local (`localhost:8000`)
1. Open **Terminal 1 (`cmd.exe`)**.
2. Change into your DynamoDB Local directory:
   ```bat
   cd C:\dynamodb_local
   ```
3. Start DynamoDB Local on port `8000`:
   ```bat
   java -Djava.library.path=./DynamoDBLocal_lib -jar DynamoDBLocal.jar -sharedDb -port 8000
   ```
4. Keep **Terminal 1** running in the background while you work with the app.

## Step 6: Run the Java Backend (`localhost:8080`)
1. Open **Terminal 2 (`cmd.exe`)**.
2. Change into the backend directory:
   ```bat
   cd "path\to\repo\project MPT"
   ```
3. *(Optional)* Run backend tests to verify service and persistence behavior:
   ```bat
   mvn test
   ```
4. Start the Java backend (`Main.java` / Maven / Gradle / compiled classes, depending on how your project is built) so it listens on **`http://localhost:8080`**.
5. Keep **Terminal 2** running while testing the frontend.

## Step 7: Install Dependencies & Run the Angular Frontend (`localhost:4200`)
1. Open **Terminal 3 (`cmd.exe`)**.
2. Change into the frontend directory:
   ```bat
   cd "path\to\repo\frontend"
   ```
3. Install all required Angular 11 packages:
   ```bat
   npm install --legacy-peer-deps
   ```
4. Enable the legacy OpenSSL provider in this `cmd.exe` session and start the dev server:
   ```bat
   set NODE_OPTIONS=--openssl-legacy-provider
   npm start
   ```
   *(If you open a brand-new `cmd.exe` window later, run `set NODE_OPTIONS=--openssl-legacy-provider` again in that window before running `npm start`.)*
5. Wait until `Compiled successfully` appears, then open **`http://localhost:4200/`** in your browser.

## Step 8: Test End-to-End CRUD & Error Handling
With DynamoDB Local (`8000`), the Java backend (`8080`), and Angular (`4200`) running:
1. **Filter & Load (`GET`):** Pick a machine (`IMM-01`, `IMM-02`, or `IMM-03`) and shift date, then confirm entries and summary totals (`Produced Qty`, `Rejected Qty`, `Net Good Qty`) load.
2. **Create (`POST`):** Submit a valid entry (`hour` `0–23`, `producedQty`, `rejectedQty`) and confirm the new row appears in the table and updates the totals.
3. **Duplicate Conflict (`409`):** Try creating another entry for the same machine, shift date, and hour, and confirm the `409` conflict error banner appears.
4. **Input Validation (`400`):** Submit an out-of-range hour (such as `24`) or invalid quantities and confirm the `400` validation error banner appears.
5. **Update & Delete (`PUT` / `DELETE`):** Edit an existing entry, save, refresh the browser to verify persistence in DynamoDB Local, and delete test rows afterward.

## Step 9: Troubleshooting
* **`'ng' is not recognized as an internal or external command`:** Run `npm start` or `npx ng serve` inside `frontend/` rather than calling `ng` globally.
* **`Error: error:0308010C:digital envelope routines::unsupported` (`ERR_OSSL_EVP_UNSUPPORTED`):** Run `set NODE_OPTIONS=--openssl-legacy-provider` in the same `cmd.exe` window before `npm start`.
* **`Error [ERR_PACKAGE_PATH_NOT_EXPORTED]` for `postcss/package.json`:** Ensure `postcss@8.4.31` is installed (`npm install --save-dev postcss@8.4.31 --legacy-peer-deps`).
* **Frontend cannot connect to `http://localhost:8080`:** Confirm DynamoDB Local is running on port `8000`, `Main.java` is running on port `8080`, and CORS headers allow `http://localhost:4200`.