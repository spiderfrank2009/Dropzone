
package com.dropzone.server;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

public class TransferServer {
    private final int port;
    private final Consumer<String> onTransfer;
    private final String accessToken = UUID.randomUUID().toString().replace("-", "");
    private final Path uploadDirectory = Paths.get("received").toAbsolutePath().normalize();

    private HttpServer server;
    private ExecutorService executor;

    public TransferServer(int port, Consumer<String> onTransfer) {
        this.port = port;
        this.onTransfer = onTransfer;
    }

    public void start() throws IOException {
        if (server != null) {
            return;
        }

        Files.createDirectories(uploadDirectory);

        server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 0);
        executor = Executors.newCachedThreadPool();

        server.setExecutor(executor);
        server.createContext("/", this::handle);
        server.start();
    }

    public boolean isRunning() {
        return server != null;
    }

    public String getAccessToken() {
        return accessToken;
    }

    public void stop() {
        if (server != null) {
            server.stop(1);
            server = null;
        }

        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        String prefix = "/" + accessToken;

        if (!path.equals(prefix) && !path.startsWith(prefix + "/")) {
            send(exchange, 404, "Not found");
            return;
        }

        String route = path.substring(prefix.length());

        if (route.isEmpty() || route.equals("/")) {
            if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
                send(exchange, 405, "Method not allowed");
                return;
            }

            sendHtml(exchange, 200, page());
            return;
        }

        if (route.equals("/upload")) {
            if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
                send(exchange, 405, "Method not allowed");
                return;
            }

            upload(exchange);
            return;
        }

        if (route.startsWith("/files/")) {
            if (!exchange.getRequestMethod().equalsIgnoreCase("GET")) {
                send(exchange, 405, "Method not allowed");
                return;
            }

            download(exchange, route.substring("/files/".length()));
            return;
        }

        send(exchange, 404, "Not found");
    }

    private void upload(HttpExchange exchange) throws IOException {
        String rawName = exchange.getRequestHeaders().getFirst("X-Filename");

        if (rawName == null || rawName.isBlank()) {
            send(exchange, 400, "Missing filename");
            return;
        }

        String name;

        try {
            name = Paths.get(URLDecoder.decode(rawName, StandardCharsets.UTF_8))
                    .getFileName()
                    .toString()
                    .replaceAll("[\\\\/:*?\"<>|]", "_")
                    .trim();
        } catch (Exception exception) {
            send(exchange, 400, "Invalid filename");
            return;
        }

        if (name.isBlank() || name.equals(".") || name.equals("..")) {
            send(exchange, 400, "Invalid filename");
            return;
        }

        Path destination = uploadDirectory.resolve(UUID.randomUUID() + "_" + name).normalize();

        if (!destination.startsWith(uploadDirectory)) {
            send(exchange, 400, "Invalid filename");
            return;
        }

        long maxBytes = 1024L * 1024L * 1024L;
        long copied = 0;

        try (InputStream input = exchange.getRequestBody();
             OutputStream output = Files.newOutputStream(destination)) {

            byte[] buffer = new byte[8192];
            int count;

            while ((count = input.read(buffer)) != -1) {
                copied += count;

                if (copied > maxBytes) {
                    output.close();
                    Files.deleteIfExists(destination);
                    send(exchange, 413, "File is larger than the 1 GB limit");
                    return;
                }

                output.write(buffer, 0, count);
            }

        } catch (IOException exception) {
            Files.deleteIfExists(destination);
            throw exception;
        }

        onTransfer.accept(name + "  •  " + Files.size(destination) + " bytes");

        send(exchange, 200, "Upload complete. You can close this page.");
    }

    private void download(HttpExchange exchange, String encodedName) throws IOException {
        String name;

        try {
            name = URLDecoder.decode(encodedName, StandardCharsets.UTF_8);
        } catch (Exception exception) {
            send(exchange, 400, "Invalid filename");
            return;
        }

        Path file = uploadDirectory.resolve(name).normalize();

        if (!file.startsWith(uploadDirectory) || !Files.isRegularFile(file)) {
            send(exchange, 404, "File not found");
            return;
        }

        exchange.getResponseHeaders().set("Content-Type", "application/octet-stream");
        exchange.getResponseHeaders().set(
                "Content-Disposition",
                "attachment; filename=\"" + file.getFileName().toString().replace("\"", "") + "\""
        );

        exchange.sendResponseHeaders(200, Files.size(file));

        try (OutputStream output = exchange.getResponseBody()) {
            Files.copy(file, output);
        }
    }

    private String page() {
        return """
                <!doctype html>
                <html lang="en">
                <head>
                  <meta charset="utf-8">
                  <meta name="viewport" content="width=device-width,initial-scale=1">
                  <title>Dropzone</title>
                  <style>
                    body {
                        margin: 0;
                        padding: 0;
                        background-color: #ffffff;
                        color: #000000;
                        font-family: Arial, Helvetica, sans-serif;
                        font-size: 13px;
                    }

                    main {
                        width: 600px;
                        margin: 35px auto;
                        padding: 15px;
                    }

                    h1 {
                        font-size: 24px;
                        font-weight: bold;
                        color: #222222;
                        margin-bottom: 10px;
                    }

                    p {
                        color: #444444;
                        line-height: 20px;
                        margin-bottom: 15px;
                    }

                    .drop {
                        margin-top: 20px;
                        padding: 25px;
                        border: 1px solid #cccccc;
                        background-color: #f7f7f7;
                        text-align: center;
                    }

                    .drop input {
                        margin-top: 15px;
                        font-family: Arial, Helvetica, sans-serif;
                        font-size: 12px;
                    }

                    button {
                        background-color: #eeeeee;
                        color: #000000;
                        border: 1px solid #999999;
                        padding: 5px 12px;
                        font-family: Arial, Helvetica, sans-serif;
                        font-size: 12px;
                        cursor: pointer;
                    }

                    button:hover {
                        background-color: #dddddd;
                    }

                    #message {
                        margin-top: 15px;
                        color: #333333;
                        font-size: 12px;
                    }
                  </style>
                </head>
                <body>
                  <main>
                    <h1>Dropzone</h1>
                    <p>Upload files here and it will be sent to the host computer.</p>
                    <div class="drop">
                      <strong>Choose files to send</strong><br>
                      <input id="files" type="file" multiple><br><br>
                      <button id="send">Upload files</button>
                    </div>
                    <div id="message"></div>
                  </main>
                  <script>
                    const token = location.pathname.split('/')[1];
                    const button = document.getElementById('send');
                    const fileInput = document.getElementById('files');
                    const message = document.getElementById('message');

                    button.onclick = async () => {
                      const files = [...fileInput.files];

                      if (!files.length) {
                        message.textContent = 'Choose at least one file first.';
                        return;
                      }

                      button.disabled = true;

                      try {
                        for (const file of files) {
                          message.textContent = 'Uploading ' + file.name + '...';

                          const response = await fetch('/' + token + '/upload', {
                            method: 'POST',
                            headers: {
                              'X-Filename': encodeURIComponent(file.name)
                            },
                            body: file
                          });

                          if (!response.ok) {
                            throw new Error(await response.text());
                          }
                        }

                        message.textContent = 'All files uploaded successfully.';
                        fileInput.value = '';
                      } catch (error) {
                        message.textContent = 'Upload failed: ' + error.message;
                      } finally {
                        button.disabled = false;
                      }
                    };
                  </script>
                </body>
                </html>
                """;
    }

    private void sendHtml(HttpExchange exchange, int status, String body) throws IOException {
        sendResponse(exchange, status, body, "text/html; charset=UTF-8");
    }

    private void send(HttpExchange exchange, int status, String body) throws IOException {
        sendResponse(exchange, status, body, "text/plain; charset=UTF-8");
    }

    private void sendResponse(HttpExchange exchange, int status, String body, String contentType)
            throws IOException {

        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();

        headers.set("Content-Type", contentType);
        headers.set("X-Content-Type-Options", "nosniff");

        exchange.sendResponseHeaders(status, bytes.length);

        try (OutputStream output = exchange.getResponseBody()) {
            output.write(bytes);
        }
    }
}
