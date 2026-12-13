
package com.dropzone;

import com.dropzone.server.TransferServer;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.Inet4Address;
import java.net.NetworkInterface;
import java.util.Enumeration;

public class Main extends Application {
    private final ObservableList<String> transfers = FXCollections.observableArrayList();

    private final Label status = new Label("Ready");
    private final Label address = new Label("Not sharing");
    private final Button startButton = new Button("Start sharing");
    private final Button copyButton = new Button("Copy address");

    private TransferServer server;
    private String shareUrl = "";
    private ImageView qrView;

    @Override
    public void start(Stage stage) {
        Label title = new Label("Dropzone");
        title.getStyleClass().add("window-title");

        Label subtitle = new Label("Local network file sharing");
        subtitle.getStyleClass().add("window-subtitle");

        VBox heading = new VBox(2, title, subtitle);

        HBox header = new HBox(heading);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(0, 0, 12, 0));

        Separator headerSeparator = new Separator();

        Label sharingLabel = new Label("Sharing");
        sharingLabel.getStyleClass().add("section-title");

        Label addressLabel = new Label("Local address:");
        addressLabel.getStyleClass().add("field-label");

        address.getStyleClass().add("address");
        address.setWrapText(true);

        Label explanation = new Label(
                "Open this address on another device connected to the same network."
        );
        explanation.getStyleClass().add("muted");
        explanation.setWrapText(true);

        copyButton.setDisable(true);
        copyButton.setOnAction(event -> {
            if (!shareUrl.isBlank()) {
                javafx.scene.input.ClipboardContent content =
                        new javafx.scene.input.ClipboardContent();

                content.putString(shareUrl);
                javafx.scene.input.Clipboard.getSystemClipboard().setContent(content);
                status.setText("Address copied.");
            }
        });

        startButton.setOnAction(event -> {
            if (server == null || !server.isRunning()) {
                startSharing();
            } else {
                stopSharing();
            }
        });

        HBox buttons = new HBox(8, startButton, copyButton);
        buttons.setAlignment(Pos.CENTER_LEFT);

        VBox connectionPanel = new VBox(
                12,
                sharingLabel,
                addressLabel,
                address,
                explanation,
                buttons
        );

        connectionPanel.getStyleClass().add("group-panel");
        connectionPanel.setPadding(new Insets(14));
        VBox.setVgrow(connectionPanel, Priority.ALWAYS);

        Label qrTitle = new Label("Scan to connect");
        qrTitle.getStyleClass().add("section-title");

        qrView = new ImageView();
        qrView.setFitWidth(150);
        qrView.setFitHeight(150);
        qrView.setPreserveRatio(true);
        qrView.setImage(createQr("Dropzone is stopped"));

        StackPane qrBackground = new StackPane(qrView);
        qrBackground.getStyleClass().add("qr-background");
        qrBackground.setPadding(new Insets(8));

        Label qrDescription = new Label("Use your phone camera");
        qrDescription.getStyleClass().add("muted");

        VBox qrPanel = new VBox(10, qrTitle, qrBackground, qrDescription);
        qrPanel.getStyleClass().add("group-panel");
        qrPanel.setAlignment(Pos.CENTER);
        qrPanel.setPadding(new Insets(14));
        qrPanel.setMinWidth(205);
        qrPanel.setPrefWidth(205);

        HBox sharingArea = new HBox(12, connectionPanel, qrPanel);
        HBox.setHgrow(connectionPanel, Priority.ALWAYS);
        sharingArea.setAlignment(Pos.TOP_LEFT);

        Label transfersTitle = new Label("Recent transfers");
        transfersTitle.getStyleClass().add("section-title");

        ListView<String> transferList = new ListView<>(transfers);
        transferList.setPlaceholder(new Label("No files received yet."));

        VBox transferPanel = new VBox(10, transfersTitle, transferList);
        transferPanel.getStyleClass().add("group-panel");
        transferPanel.setPadding(new Insets(14));
        VBox.setVgrow(transferList, Priority.ALWAYS);

        HBox statusBar = new HBox(status);
        statusBar.getStyleClass().add("status-bar");
        statusBar.setAlignment(Pos.CENTER_LEFT);
        statusBar.setPadding(new Insets(7, 10, 7, 10));

        BorderPane layout = new BorderPane();
        layout.setTop(new VBox(10, header, headerSeparator));
        layout.setCenter(new VBox(12, sharingArea, transferPanel));
        layout.setBottom(statusBar);
        layout.setPadding(new Insets(14));

        Scene scene = new Scene(layout, 760, 560);
        scene.getStylesheets().add(
                getClass().getResource("/styles/app.css").toExternalForm()
        );

        stage.setTitle("Dropzone");
        stage.setMinWidth(620);
        stage.setMinHeight(470);
        stage.setWidth(760);
        stage.setHeight(560);
        stage.setScene(scene);
        stage.show();

        stage.setOnCloseRequest(event -> stopServer());

        status.setText("Ready. Start sharing to receive files.");
    }

    private void startSharing() {
        try {
            String ip = findLanAddress();

            server = new TransferServer(
                    8080,
                    transfer -> Platform.runLater(() -> transfers.add(0, transfer))
            );

            server.start();

            shareUrl = "http://" + ip + ":8080/" + server.getAccessToken();

            address.setText(shareUrl);
            startButton.setText("Stop sharing");
            copyButton.setDisable(false);

            updateQr(shareUrl);

            status.setText("Sharing is active.");

        } catch (Exception exception) {
            stopServer();
            shareUrl = "";
            address.setText("Not sharing");
            startButton.setText("Start sharing");
            copyButton.setDisable(true);
            updateQr("Dropzone is stopped");
            status.setText("Could not start sharing: " + exception.getMessage());
        }
    }

    private void updateQr(String value) {
        if (qrView != null) {
            qrView.setImage(createQr(value));
        }
    }

    private void stopSharing() {
        stopServer();

        shareUrl = "";
        address.setText("Not sharing");
        startButton.setText("Start sharing");
        copyButton.setDisable(true);

        updateQr("Dropzone is stopped");

        status.setText("Sharing stopped.");
    }

    private void stopServer() {
        if (server != null) {
            server.stop();
            server = null;
        }
    }

    private String findLanAddress() throws Exception {
        Enumeration<NetworkInterface> interfaces =
                NetworkInterface.getNetworkInterfaces();

        while (interfaces.hasMoreElements()) {
            NetworkInterface network = interfaces.nextElement();

            if (!network.isUp() || network.isLoopback() || network.isVirtual()) {
                continue;
            }

            Enumeration<java.net.InetAddress> addresses =
                    network.getInetAddresses();

            while (addresses.hasMoreElements()) {
                java.net.InetAddress candidate = addresses.nextElement();

                if (candidate instanceof Inet4Address
                        && !candidate.isLoopbackAddress()
                        && !candidate.isLinkLocalAddress()) {
                    return candidate.getHostAddress();
                }
            }
        }

        throw new IllegalStateException(
                "No active LAN IPv4 address was found."
        );
    }

    private Image createQr(String value) {
        try {
            BitMatrix matrix = new QRCodeWriter().encode(
                    value,
                    BarcodeFormat.QR_CODE,
                    240,
                    240
            );

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            MatrixToImageWriter.writeToStream(matrix, "PNG", output);

            return new Image(
                    new ByteArrayInputStream(output.toByteArray())
            );

        } catch (Exception exception) {
            return null;
        }
    }

    @Override
    public void stop() {
        stopServer();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
