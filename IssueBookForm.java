package scanner;

import com.github.sarxos.webcam.Webcam;
import com.github.sarxos.webcam.WebcamPanel;
import com.github.sarxos.webcam.WebcamResolution;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.NotFoundException;
import com.google.zxing.Result;
import com.google.zxing.client.j2se.BufferedImageLuminanceSource;
import com.google.zxing.common.HybridBinarizer;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.color.ColorSpace;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.awt.image.ColorConvertOp;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class WebcamScanner extends JDialog {
    private static final int WEBCAM_SCAN_INTERVAL_MS = 35;
    private static final int PHONE_SCAN_INTERVAL_MS = 80;
    private static final int PHONE_CONNECT_TIMEOUT_MS = 800;
    private static final int PHONE_READ_TIMEOUT_MS = 800;
    private static final int MAX_SCAN_DIMENSION = 1280;
    private static final int PHONE_PREVIEW_UPDATE_INTERVAL = 6;
    private static final int PREFERRED_CAMERA_WIDTH = 1280;
    private static final int PREFERRED_CAMERA_HEIGHT = 720;
    private static final int MAX_CAMERA_PIXELS = 1280 * 720;
    private static final int MAX_VIRTUAL_CAMERA_PIXELS = 1920 * 1080;
    private static final double PREVIEW_FPS_LIMIT = 24.0;
    private static String preferredCameraName;
    private static String preferredPhoneUrl = "http://192.168.0.1:8080/shot.jpg";

    public enum ScanMode {
        BOOK,
        STUDENT,
        GENERIC
    }

    private Webcam webcam;
    private String scannedResult;
    private AtomicBoolean running = new AtomicBoolean(true);
    private Thread scannerThread;
    private final ScanMode scanMode;
    private final List<Webcam> availableWebcams;
    private JComboBox<String> cameraSelector;
    private JPanel previewContainer;
    private WebcamPanel webcamPanel;
    private JLabel statusLabel;
    private JLabel phonePreviewLabel;
    private boolean usingPhoneUrl;
    private int phonePreviewCounter;

    public WebcamScanner(Frame parent) {
        this(parent, ScanMode.GENERIC);
    }

    public WebcamScanner(Frame parent, ScanMode scanMode) {
        super(parent, "Scan Barcode", true);
        this.scanMode = scanMode;
        setSize(new Dimension(760, 560));
        setLocationRelativeTo(parent);
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        availableWebcams = new ArrayList<>(Webcam.getWebcams());
        if (!availableWebcams.isEmpty()) {
            webcam = chooseInitialWebcam();
            configureWebcam(webcam);
        }

        buildUi();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                stopScanner();
            }
        });

        if (webcam != null) {
            preferredCameraName = webcam.getName();
            useWebcamPreview();
            startScannerThread();
        } else {
            statusLabel.setText("No local webcam found. Use Phone URL instead.");
            usePhonePreview();
        }
    }

    private void buildUi() {
        JPanel root = new JPanel(new BorderLayout());

        JPanel topPanel = new JPanel(new BorderLayout(8, 0));
        JLabel hintLabel = new JLabel(getHintText(), SwingConstants.CENTER);
        hintLabel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        topPanel.add(hintLabel, BorderLayout.CENTER);

        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        controls.setOpaque(false);

        controls.add(new JLabel("Camera:"));
        cameraSelector = createCameraSelector();
        controls.add(cameraSelector);

        JButton refreshButton = new JButton("Refresh");
        refreshButton.addActionListener(this::refreshCameraList);
        controls.add(refreshButton);

        JButton phoneUrlButton = new JButton("Phone URL");
        phoneUrlButton.addActionListener(this::configurePhoneUrl);
        controls.add(phoneUrlButton);

        topPanel.add(controls, BorderLayout.EAST);
        root.add(topPanel, BorderLayout.NORTH);

        previewContainer = new JPanel(new BorderLayout());
        previewContainer.setBackground(Color.BLACK);
        root.add(previewContainer, BorderLayout.CENTER);

        statusLabel = new JLabel(" ");
        statusLabel.setBorder(BorderFactory.createEmptyBorder(6, 8, 8, 8));
        statusLabel.setForeground(new Color(255, 210, 120));
        root.add(statusLabel, BorderLayout.SOUTH);

        add(root);
    }

    private JComboBox<String> createCameraSelector() {
        String[] names = availableWebcams.stream().map(Webcam::getName).toArray(String[]::new);
        JComboBox<String> selector = new JComboBox<>(names);
        selector.setPreferredSize(new Dimension(220, 28));
        if (webcam != null) {
            selector.setSelectedItem(webcam.getName());
        }
        selector.addActionListener(this::handleCameraSelection);
        selector.setEnabled(!availableWebcams.isEmpty());
        return selector;
    }

    private void useWebcamPreview() {
        usingPhoneUrl = false;
        if (webcamPanel != null) {
            previewContainer.remove(webcamPanel);
        }
        webcamPanel = createWebcamPanel(webcam);
        previewContainer.removeAll();
        previewContainer.add(webcamPanel, BorderLayout.CENTER);
        previewContainer.revalidate();
        previewContainer.repaint();
    }

    private void usePhonePreview() {
        usingPhoneUrl = true;
        if (phonePreviewLabel == null) {
            phonePreviewLabel = new JLabel(
                    "<html><div style='text-align:center'>Phone camera preview will appear here.<br>" +
                            "For faster scanning, use a live stream URL such as http://phone-ip:8080/video<br>" +
                            "If your app only supports snapshots, use http://phone-ip:8080/shot.jpg</div></html>",
                    SwingConstants.CENTER);
            phonePreviewLabel.setForeground(Color.WHITE);
            phonePreviewLabel.setOpaque(true);
            phonePreviewLabel.setBackground(Color.DARK_GRAY);
        }
        previewContainer.removeAll();
        previewContainer.add(phonePreviewLabel, BorderLayout.CENTER);
        previewContainer.revalidate();
        previewContainer.repaint();
    }

    private void disposeDialogAndStop() {
        stopScanner();
        dispose();
    }

    private void stopScanner() {
        running.set(false);
        if (webcam != null && webcam.isOpen()) {
            webcam.close();
        }
        if (webcamPanel != null) {
            webcamPanel.stop();
        }
        if (scannerThread != null && scannerThread.isAlive()) {
            scannerThread.interrupt();
        }
    }

    private Webcam chooseInitialWebcam() {
        if (preferredCameraName != null) {
            for (Webcam candidate : availableWebcams) {
                if (preferredCameraName.equals(candidate.getName())) {
                    return candidate;
                }
            }
        }
        return availableWebcams.get(0);
    }

    private void configureWebcam(Webcam camera) {
        if (camera == null) {
            return;
        }
        if (camera.isOpen()) {
            camera.close();
        }

        Dimension[] supportedSizes = camera.getViewSizes();
        Dimension selectedSize = pickPreferredSize(camera.getName(), supportedSizes);
        if (selectedSize != null) {
            camera.setViewSize(selectedSize);
        }
    }

    private void handleCameraSelection(ActionEvent event) {
        if (cameraSelector == null) {
            return;
        }

        String selectedName = (String) cameraSelector.getSelectedItem();
        if (selectedName == null) {
            return;
        }
        if (webcam != null && selectedName.equals(webcam.getName()) && !usingPhoneUrl) {
            return;
        }

        for (Webcam candidate : availableWebcams) {
            if (!selectedName.equals(candidate.getName())) {
                continue;
            }

            String openError = probeCamera(candidate);
            if (openError != null) {
                statusLabel.setText("Selected camera could not be opened.");
                JOptionPane.showMessageDialog(this,
                        "The selected camera could not be opened by this app.\n\n"
                                + "Camera: " + selectedName + "\n"
                                + "Reason: " + openError + "\n\n"
                                + "Use Phone URL if you want to scan from your mobile camera directly.",
                        "Camera Not Supported", JOptionPane.WARNING_MESSAGE);
                return;
            }

            stopScanner();
            running = new AtomicBoolean(true);
            webcam = candidate;
            preferredCameraName = selectedName;
            configureWebcam(webcam);
            useWebcamPreview();
            statusLabel.setText("Using camera: " + selectedName);
            startScannerThread();
            return;
        }
    }

    private void refreshCameraList(ActionEvent event) {
        String currentSelection = cameraSelector != null ? (String) cameraSelector.getSelectedItem() : null;
        availableWebcams.clear();
        availableWebcams.addAll(Webcam.getWebcams());

        DefaultComboBoxModel<String> model = new DefaultComboBoxModel<>(
                availableWebcams.stream().map(Webcam::getName).toArray(String[]::new));
        cameraSelector.setModel(model);
        cameraSelector.setEnabled(!availableWebcams.isEmpty());

        if (!availableWebcams.isEmpty()) {
            String selectedName = currentSelection != null ? currentSelection : preferredCameraName;
            if (selectedName != null) {
                cameraSelector.setSelectedItem(selectedName);
            }
            if (cameraSelector.getSelectedItem() == null) {
                cameraSelector.setSelectedItem(availableWebcams.get(0).getName());
            }
        } else {
            statusLabel.setText("No local webcam detected. Phone URL is still available.");
        }
    }

    private void configurePhoneUrl(ActionEvent event) {
        String input = JOptionPane.showInputDialog(
                this,
                "Enter a phone camera URL.\n"
                        + "Faster option: http://phone-ip:8080/video\n"
                        + "Fallback snapshot: http://phone-ip:8080/shot.jpg",
                preferredPhoneUrl);

        if (input == null) {
            return;
        }

        String normalized = normalizePhoneUrl(input.trim());
        if (normalized.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Phone URL cannot be empty.", "Error", JOptionPane.ERROR_MESSAGE);
            return;
        }

        stopScanner();
        running = new AtomicBoolean(true);
        preferredPhoneUrl = normalized;
        usePhonePreview();
        statusLabel.setText("Using phone URL: " + normalized);
        startScannerThread();
    }

    public String getResult() {
        return scannedResult;
    }

    private void startScannerThread() {
        scannerThread = new Thread(() -> {
            if (!usingPhoneUrl && webcamPanel != null) {
                webcamPanel.start();
            }

            Map<DecodeHintType, Object> hints = new EnumMap<>(DecodeHintType.class);
            hints.put(DecodeHintType.POSSIBLE_FORMATS, getFormatsForMode());
            MultiFormatReader reader = new MultiFormatReader();
            reader.setHints(hints);
            int frameCounter = 0;

            if (usingPhoneUrl && isLikelyStreamUrl(preferredPhoneUrl)) {
                frameCounter = scanPhoneStream(reader, preferredPhoneUrl, frameCounter);
            }

            while (running.get()) {
                try {
                    Thread.sleep(usingPhoneUrl ? PHONE_SCAN_INTERVAL_MS : WEBCAM_SCAN_INTERVAL_MS);
                } catch (InterruptedException e) {
                    break;
                }

                BufferedImage image = usingPhoneUrl ? fetchPhoneFrame(preferredPhoneUrl) : fetchWebcamFrame();
                if (image == null) {
                    continue;
                }

                if (usingPhoneUrl && phonePreviewCounter++ % PHONE_PREVIEW_UPDATE_INTERVAL == 0) {
                    updatePhonePreview(image);
                }

                BufferedImage scanImage = prepareImageForScanning(image);

                try {
                    Result result = decodeFrame(reader, scanImage, frameCounter++);
                    if (result != null) {
                        scannedResult = normalizeResult(result.getText());
                        Toolkit.getDefaultToolkit().beep();
                        SwingUtilities.invokeLater(this::disposeDialogAndStop);
                        break;
                    }
                } catch (NotFoundException ignored) {
                } catch (Exception ignored) {
                }
            }
        }, "scanner-thread");
        scannerThread.setDaemon(true);
        scannerThread.start();
    }

    private int scanPhoneStream(MultiFormatReader reader, String phoneUrl, int frameCounter) {
        SwingUtilities.invokeLater(
                () -> statusLabel.setText("Reading phone stream: " + phoneUrl));

        while (running.get()) {
            HttpURLConnection connection = null;
            try {
                connection = openPhoneConnection(phoneUrl);
                String contentType = connection.getContentType();
                try (InputStream input = connection.getInputStream()) {
                    if (contentType != null && contentType.toLowerCase().contains("multipart/")) {
                        String boundary = extractBoundary(contentType);
                        frameCounter = readMultipartStream(reader, input, boundary, frameCounter);
                    } else {
                        frameCounter = readJpegByteStream(reader, input, frameCounter);
                    }
                }
            } catch (IOException ex) {
                SwingUtilities.invokeLater(() -> statusLabel.setText(
                        "Phone stream unavailable. Falling back or retrying. Check Wi-Fi strength and stream URL."));
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }

            if (running.get()) {
                try {
                    Thread.sleep(250);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }

        return frameCounter;
    }

    private BufferedImage fetchWebcamFrame() {
        if (webcam == null || !webcam.isOpen()) {
            return null;
        }
        return webcam.getImage();
    }

    private BufferedImage fetchPhoneFrame(String phoneUrl) {
        try {
            HttpURLConnection connection = openPhoneConnection(phoneUrl);
            try {
                BufferedImage image = ImageIO.read(connection.getInputStream());
                if (image != null) {
                    SwingUtilities.invokeLater(() -> statusLabel.setText("Reading phone camera: " + phoneUrl));
                }
                return image;
            } finally {
                connection.disconnect();
            }
        } catch (IOException ex) {
            SwingUtilities.invokeLater(
                    () -> statusLabel.setText("Unable to read phone URL. Check the address and keep phone + PC on same Wi-Fi."));
            return null;
        }
    }

    private HttpURLConnection openPhoneConnection(String phoneUrl) throws IOException {
        URL url = new URL(phoneUrl);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setConnectTimeout(PHONE_CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(PHONE_READ_TIMEOUT_MS);
        connection.setUseCaches(false);
        connection.setRequestProperty("Cache-Control", "no-cache");
        connection.setRequestProperty("Pragma", "no-cache");
        return connection;
    }

    private void updatePhonePreview(BufferedImage image) {
        if (!usingPhoneUrl || phonePreviewLabel == null || image == null) {
            return;
        }

        SwingUtilities.invokeLater(() -> {
            int targetWidth = Math.max(1, previewContainer.getWidth());
            int targetHeight = Math.max(1, previewContainer.getHeight());
            Image scaled = image.getScaledInstance(targetWidth, targetHeight, Image.SCALE_FAST);
            phonePreviewLabel.setText("");
            phonePreviewLabel.setIcon(new ImageIcon(scaled));
        });
    }

    private BufferedImage prepareImageForScanning(BufferedImage image) {
        if (image == null) {
            return null;
        }

        int width = image.getWidth();
        int height = image.getHeight();
        int longestSide = Math.max(width, height);
        if (longestSide <= MAX_SCAN_DIMENSION) {
            return image;
        }

        double scale = (double) MAX_SCAN_DIMENSION / longestSide;
        int targetWidth = Math.max(1, (int) Math.round(width * scale));
        int targetHeight = Math.max(1, (int) Math.round(height * scale));

        BufferedImage resized = new BufferedImage(targetWidth, targetHeight, BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = resized.createGraphics();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(image, 0, 0, targetWidth, targetHeight, null);
        g2.dispose();
        return resized;
    }

    private String probeCamera(Webcam camera) {
        if (camera == null) {
            return "Camera not found";
        }

        List<Dimension> sizesToTry = getProbeSizes(camera.getName(), camera.getViewSizes());
        String lastError = "Unknown camera error";

        for (Dimension size : sizesToTry) {
            try {
                if (camera.isOpen()) {
                    camera.close();
                }
                camera.setViewSize(size);
                camera.open();
                BufferedImage image = camera.getImage();
                if (image != null) {
                    camera.close();
                    camera.setViewSize(size);
                    return null;
                }
                lastError = "Camera opened but did not return frames at " + formatSize(size);
            } catch (Exception ex) {
                String message = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
                lastError = message + " at " + formatSize(size);
            } finally {
                try {
                    if (camera.isOpen()) {
                        camera.close();
                    }
                } catch (Exception ignored) {
                }
            }
        }

        return lastError;
    }

    private Dimension pickPreferredSize(String cameraName, Dimension[] supportedSizes) {
        if (supportedSizes == null || supportedSizes.length == 0) {
            return null;
        }

        List<Dimension> ordered = getProbeSizes(cameraName, supportedSizes);
        return ordered.isEmpty() ? supportedSizes[0] : ordered.get(0);
    }

    private List<Dimension> getProbeSizes(String cameraName, Dimension[] supportedSizes) {
        List<Dimension> sizes = new ArrayList<>(Arrays.asList(supportedSizes));
        if (sizes.isEmpty()) {
            return sizes;
        }

        boolean virtualCamera = isVirtualCamera(cameraName);
        Dimension preferred = getPreferredCameraSize(cameraName);
        sizes.sort((a, b) -> {
            int scoreA = scoreCameraSize(a, preferred, virtualCamera);
            int scoreB = scoreCameraSize(b, preferred, virtualCamera);
            return Integer.compare(scoreA, scoreB);
        });
        return sizes;
    }

    private Dimension getPreferredCameraSize(String cameraName) {
        Dimension hd = new Dimension(PREFERRED_CAMERA_WIDTH, PREFERRED_CAMERA_HEIGHT);
        if (isVirtualCamera(cameraName)) {
            return hd;
        }

        Dimension hdFourThree = new Dimension(1024, 768);
        Dimension vga = WebcamResolution.VGA.getSize();
        return scanMode == ScanMode.BOOK || scanMode == ScanMode.STUDENT ? hdFourThree : vga;
    }

    private int scoreCameraSize(Dimension size, Dimension preferred, boolean virtualCamera) {
        int distance = Math.abs(size.width - preferred.width) + Math.abs(size.height - preferred.height);
        int pixels = size.width * size.height;
        int maxPixels = virtualCamera ? MAX_VIRTUAL_CAMERA_PIXELS : MAX_CAMERA_PIXELS;
        int penalty = pixels < preferred.width * preferred.height ? 100000 : 0;
        int oversizePenalty = pixels > maxPixels ? pixels - maxPixels : 0;
        int aspectPenalty = Math.abs(size.width * preferred.height - size.height * preferred.width);
        return penalty + oversizePenalty + aspectPenalty + distance;
    }

    private boolean isVirtualCamera(String cameraName) {
        if (cameraName == null) {
            return false;
        }

        String normalized = cameraName.toLowerCase();
        return normalized.contains("obs")
                || normalized.contains("droidcam")
                || normalized.contains("virtual")
                || normalized.contains("iriun")
                || normalized.contains("camo");
    }

    private String formatSize(Dimension size) {
        return size.width + "x" + size.height;
    }

    private WebcamPanel createWebcamPanel(Webcam camera) {
        WebcamPanel panel = new WebcamPanel(camera, new Dimension(640, 480), false);
        panel.setFPSDisplayed(false);
        panel.setFPSLimited(true);
        panel.setFPSLimit(PREVIEW_FPS_LIMIT);
        panel.setAntialiasingEnabled(true);
        panel.setFillArea(true);
        panel.setMirrored(false);
        return panel;
    }

    private Result decodeFrame(MultiFormatReader reader, BufferedImage image, int frameCounter)
            throws NotFoundException {
        BufferedImage centerCrop = cropCenter(image, 0.65);
        BufferedImage[] fastCandidates = new BufferedImage[] {
                centerCrop,
                toGrayscale(centerCrop)
        };

        for (BufferedImage candidate : fastCandidates) {
            Result decoded = tryDecode(reader, candidate, false);
            if (decoded != null) {
                return decoded;
            }
        }

        if (frameCounter % 4 != 0) {
            throw NotFoundException.getNotFoundInstance();
        }

        BufferedImage[] fallbackCandidates = new BufferedImage[] {
                image,
                cropCenter(image, 0.85),
                toGrayscale(image),
                toGrayscale(cropCenter(image, 0.85))
        };

        for (BufferedImage candidate : fallbackCandidates) {
            Result decoded = tryDecode(reader, candidate, true);
            if (decoded != null) {
                return decoded;
            }
        }

        throw NotFoundException.getNotFoundInstance();
    }

    private Result tryDecode(MultiFormatReader reader, BufferedImage image, boolean allowInvert) {
        if (image == null) {
            return null;
        }

        BufferedImageLuminanceSource source = new BufferedImageLuminanceSource(image);
        Result decoded = decodeBitmap(reader, new BinaryBitmap(new HybridBinarizer(source)));
        if (decoded != null) {
            return decoded;
        }

        if (!allowInvert) {
            return null;
        }

        return decodeBitmap(reader, new BinaryBitmap(new HybridBinarizer(source.invert())));
    }

    private Result decodeBitmap(MultiFormatReader reader, BinaryBitmap bitmap) {
        try {
            return reader.decodeWithState(bitmap);
        } catch (NotFoundException ignored) {
            return null;
        } finally {
            reader.reset();
        }
    }

    private BufferedImage toGrayscale(BufferedImage image) {
        BufferedImage grayscale = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_BYTE_GRAY);
        new ColorConvertOp(ColorSpace.getInstance(ColorSpace.CS_GRAY), null).filter(image, grayscale);
        return grayscale;
    }

    private BufferedImage cropCenter(BufferedImage image, double cropRatio) {
        if (image == null || cropRatio <= 0 || cropRatio >= 1) {
            return image;
        }

        int width = Math.max(1, (int) Math.round(image.getWidth() * cropRatio));
        int height = Math.max(1, (int) Math.round(image.getHeight() * cropRatio));
        int x = Math.max(0, (image.getWidth() - width) / 2);
        int y = Math.max(0, (image.getHeight() - height) / 2);

        BufferedImage cropped = image.getSubimage(x, y, width, height);
        BufferedImage copy = new BufferedImage(cropped.getWidth(), cropped.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g2 = copy.createGraphics();
        g2.drawImage(cropped, 0, 0, null);
        g2.dispose();
        return copy;
    }

    private String normalizeResult(String rawResult) {
        if (rawResult == null) {
            return null;
        }

        return rawResult
                .replace("\uFEFF", "")
                .replace("\r", "")
                .replace("\n", "")
                .trim();
    }

    private String normalizePhoneUrl(String rawUrl) {
        if (rawUrl == null) {
            return "";
        }

        String normalized = rawUrl.trim();
        if (normalized.isEmpty()) {
            return "";
        }

        if (!normalized.startsWith("http://") && !normalized.startsWith("https://")) {
            normalized = "http://" + normalized;
        }

        if (hasExplicitPhonePath(normalized)) {
            return normalized;
        }

        if (normalized.endsWith("/")) {
            return normalized + "shot.jpg";
        }

        int lastSlash = normalized.lastIndexOf('/');
        int schemeIndex = normalized.indexOf("://");
        int hostStart = schemeIndex >= 0 ? schemeIndex + 3 : 0;
        boolean hasPath = lastSlash >= hostStart;
        return hasPath ? normalized : normalized + "/shot.jpg";
    }

    private boolean hasExplicitPhonePath(String url) {
        String normalized = url.toLowerCase();
        return normalized.endsWith("/shot.jpg")
                || normalized.endsWith("/video")
                || normalized.endsWith("/videofeed")
                || normalized.endsWith("/mjpeg")
                || normalized.endsWith("/mjpegfeed")
                || normalized.endsWith(".mjpg")
                || normalized.endsWith(".mjpeg");
    }

    private boolean isLikelyStreamUrl(String phoneUrl) {
        if (phoneUrl == null) {
            return false;
        }

        String normalized = phoneUrl.toLowerCase();
        return normalized.endsWith("/video")
                || normalized.endsWith("/videofeed")
                || normalized.endsWith("/mjpeg")
                || normalized.endsWith("/mjpegfeed")
                || normalized.endsWith(".mjpg")
                || normalized.endsWith(".mjpeg");
    }

    private int readMultipartStream(MultiFormatReader reader, InputStream input, String boundary, int frameCounter)
            throws IOException {
        byte[] boundaryBytes = boundary != null && !boundary.isBlank()
                ? boundary.getBytes(StandardCharsets.ISO_8859_1)
                : null;
        ByteArrayOutputStream headerBuffer = new ByteArrayOutputStream();
        ByteArrayOutputStream imageBuffer = new ByteArrayOutputStream(64 * 1024);

        while (running.get()) {
            headerBuffer.reset();
            if (!readHeaders(input, headerBuffer)) {
                break;
            }

            String headers = headerBuffer.toString(StandardCharsets.ISO_8859_1);
            int contentLength = extractContentLength(headers);
            imageBuffer.reset();

            if (contentLength > 0) {
                if (!readExactBytes(input, imageBuffer, contentLength)) {
                    break;
                }
            } else if (!readUntilBoundary(input, imageBuffer, boundaryBytes)) {
                break;
            }

            frameCounter = handlePhoneStreamFrame(reader, imageBuffer.toByteArray(), frameCounter);
            if (scannedResult != null) {
                break;
            }
        }

        return frameCounter;
    }

    private int readJpegByteStream(MultiFormatReader reader, InputStream input, int frameCounter) throws IOException {
        ByteArrayOutputStream imageBuffer = new ByteArrayOutputStream(64 * 1024);
        int previous = -1;

        while (running.get()) {
            int current = input.read();
            if (current < 0) {
                break;
            }

            if (previous == 0xFF && current == 0xD8) {
                imageBuffer.reset();
                imageBuffer.write(0xFF);
            }

            if (imageBuffer.size() > 0) {
                imageBuffer.write(current);
                if (previous == 0xFF && current == 0xD9) {
                    frameCounter = handlePhoneStreamFrame(reader, imageBuffer.toByteArray(), frameCounter);
                    if (scannedResult != null) {
                        break;
                    }
                    imageBuffer.reset();
                }
            }

            previous = current;
        }

        return frameCounter;
    }

    private int handlePhoneStreamFrame(MultiFormatReader reader, byte[] jpegBytes, int frameCounter) {
        if (jpegBytes == null || jpegBytes.length == 0) {
            return frameCounter;
        }

        try {
            BufferedImage image = ImageIO.read(new java.io.ByteArrayInputStream(jpegBytes));
            if (image == null) {
                return frameCounter;
            }

            if (phonePreviewCounter++ % PHONE_PREVIEW_UPDATE_INTERVAL == 0) {
                updatePhonePreview(image);
            }

            BufferedImage scanImage = prepareImageForScanning(image);
            Result result = decodeFrame(reader, scanImage, frameCounter++);
            if (result != null) {
                scannedResult = normalizeResult(result.getText());
                Toolkit.getDefaultToolkit().beep();
                SwingUtilities.invokeLater(this::disposeDialogAndStop);
            }
            return frameCounter;
        } catch (NotFoundException ignored) {
            return frameCounter;
        } catch (Exception ignored) {
            return frameCounter;
        }
    }

    private boolean readHeaders(InputStream input, ByteArrayOutputStream headerBuffer) throws IOException {
        int matched = 0;
        byte[] separator = new byte[] { '\r', '\n', '\r', '\n' };

        while (running.get()) {
            int value = input.read();
            if (value < 0) {
                return false;
            }

            headerBuffer.write(value);
            if (value == separator[matched]) {
                matched++;
                if (matched == separator.length) {
                    return true;
                }
            } else {
                matched = value == separator[0] ? 1 : 0;
            }
        }

        return false;
    }

    private int extractContentLength(String headers) {
        if (headers == null || headers.isBlank()) {
            return -1;
        }

        for (String line : headers.split("\\r?\\n")) {
            int separatorIndex = line.indexOf(':');
            if (separatorIndex < 0) {
                continue;
            }

            String name = line.substring(0, separatorIndex).trim();
            if (!"content-length".equalsIgnoreCase(name)) {
                continue;
            }

            try {
                return Integer.parseInt(line.substring(separatorIndex + 1).trim());
            } catch (NumberFormatException ignored) {
                return -1;
            }
        }

        return -1;
    }

    private boolean readExactBytes(InputStream input, ByteArrayOutputStream output, int bytesToRead) throws IOException {
        byte[] buffer = new byte[8192];
        int remaining = bytesToRead;

        while (running.get() && remaining > 0) {
            int read = input.read(buffer, 0, Math.min(buffer.length, remaining));
            if (read < 0) {
                return false;
            }
            output.write(buffer, 0, read);
            remaining -= read;
        }

        return remaining == 0;
    }

    private boolean readUntilBoundary(InputStream input, ByteArrayOutputStream output, byte[] boundaryBytes)
            throws IOException {
        if (boundaryBytes == null || boundaryBytes.length == 0) {
            return false;
        }

        byte[] matchTarget = new byte[2 + boundaryBytes.length];
        matchTarget[0] = '\r';
        matchTarget[1] = '\n';
        System.arraycopy(boundaryBytes, 0, matchTarget, 2, boundaryBytes.length);

        ByteArrayOutputStream rolling = new ByteArrayOutputStream(matchTarget.length + 4);
        while (running.get()) {
            int value = input.read();
            if (value < 0) {
                return false;
            }

            rolling.write(value);
            byte[] data = rolling.toByteArray();
            if (endsWith(data, matchTarget)) {
                byte[] frameBytes = Arrays.copyOf(data, Math.max(0, data.length - matchTarget.length));
                output.write(frameBytes);
                return true;
            }
        }

        return false;
    }

    private boolean endsWith(byte[] data, byte[] suffix) {
        if (data.length < suffix.length) {
            return false;
        }

        int offset = data.length - suffix.length;
        for (int i = 0; i < suffix.length; i++) {
            if (data[offset + i] != suffix[i]) {
                return false;
            }
        }
        return true;
    }

    private String extractBoundary(String contentType) {
        if (contentType == null) {
            return null;
        }

        for (String part : contentType.split(";")) {
            String trimmed = part.trim();
            if (!trimmed.toLowerCase().startsWith("boundary=")) {
                continue;
            }

            String boundary = trimmed.substring("boundary=".length()).trim();
            if (boundary.startsWith("\"") && boundary.endsWith("\"") && boundary.length() > 1) {
                boundary = boundary.substring(1, boundary.length() - 1);
            }
            if (!boundary.startsWith("--")) {
                boundary = "--" + boundary;
            }
            return boundary;
        }

        return null;
    }

    private EnumSet<BarcodeFormat> getFormatsForMode() {
        return switch (scanMode) {
            case BOOK -> EnumSet.of(
                    BarcodeFormat.EAN_13,
                    BarcodeFormat.EAN_8,
                    BarcodeFormat.UPC_A,
                    BarcodeFormat.UPC_E,
                    BarcodeFormat.CODE_128);
            case STUDENT -> EnumSet.of(
                    BarcodeFormat.QR_CODE,
                    BarcodeFormat.CODE_128,
                    BarcodeFormat.CODE_39);
            case GENERIC -> EnumSet.of(
                    BarcodeFormat.QR_CODE,
                    BarcodeFormat.CODE_128,
                    BarcodeFormat.CODE_39,
                    BarcodeFormat.EAN_13,
                    BarcodeFormat.EAN_8,
                    BarcodeFormat.UPC_A,
                    BarcodeFormat.UPC_E);
        };
    }

    private String getHintText() {
        return switch (scanMode) {
            case BOOK -> "Center the book barcode inside the camera view.";
            case STUDENT -> "Center the student QR code or ID barcode inside the camera view.";
            case GENERIC -> "Hold the barcode steady in front of the camera.";
        };
    }
}
