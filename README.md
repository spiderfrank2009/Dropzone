# Dropzone

Dropzone is a simple local-network file sharing application built with Java and JavaFX.

Send files between devices on the same network using a browser. No accounts or external file hosting required.

## Features

- Share files between devices on your local network.
- Scan a QR code to open the upload page.
- Upload multiple files at once.
- Files are saved locally on the computer running Dropzone.
- Supports files up to 1 GB.

## Download

You can download Dropzone in either of these ways:

**Download ZIP**

1. Visit the [Dropzone GitHub repository](https://github.com/spiderfrank2009/Dropzone).
2. Click the green **Code** button.
3. Select **Download ZIP**.
4. Extract the downloaded ZIP file.

**Clone with Git**

```bash
git clone https://github.com/spiderfrank2009/Dropzone.git
cd Dropzone
```

## Requirements

Before running Dropzone, install:

- [Java JDK 21 or newer](https://adoptium.net/)
- [Apache Maven 3.9 or newer](https://maven.apache.org/download.cgi)

Verify your installations:

```bash
java -version
mvn -version
```

## Installation and Running

Open a terminal inside the Dropzone project folder.

Run:

```bash
mvn clean javafx:run
```

Maven will download the required dependencies and launch Dropzone.

## How to Use

1. Open Dropzone on your computer.
2. Start the file sharing server.
3. Scan the displayed QR code with another device on the same Wi-Fi network, or open the displayed address in a browser.
4. Select the files you want to send.
5. Click **Upload files**.
6. Uploaded files will appear in the `received` folder on the computer running Dropzone.

## Building

To compile and package the project:

```bash
mvn clean package
```

The generated build files will be located in:

```text
target/
```

## Network Information

Dropzone runs a local HTTP server on port `8080`.

Both devices need to be connected to the same local network. Your computer's firewall may need to allow incoming connections on port `8080`.

Dropzone is intended for trusted local networks. Avoid exposing its HTTP server directly to the public internet.

## License

Dropzone is licensed under the **MIT License**.

You are free to use, copy, modify, merge, publish, distribute, sublicense, and sell copies of the software, subject to the conditions of the MIT License.

See the [LICENSE](LICENSE) file for the full license text.
