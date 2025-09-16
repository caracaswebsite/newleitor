package com.zebra.rfid.demo.sdksample;

import android.content.Context;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.core.Camera;
import androidx.camera.core.FocusMeteringAction;
import androidx.camera.core.MeteringPoint;
import androidx.camera.core.MeteringPointFactory;
import androidx.camera.view.SurfaceOrientedMeteringPointFactory;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CameraCaptureManager {
    private static final String TAG = "CameraCaptureMgr";
    private static CameraCaptureManager instance;

    private final Context appContext;
    private ImageCapture imageCapture;
    private Camera camera;
    private ExecutorService cameraExecutor;
    private boolean initialized = false;

    public interface CaptureCallback {
        void onCaptured(byte[] jpegBytes);
        void onError(String error);
    }

    private CameraCaptureManager(Context context) {
        this.appContext = context.getApplicationContext();
        this.cameraExecutor = Executors.newSingleThreadExecutor();
    }

    public static synchronized CameraCaptureManager getInstance(Context ctx) {
        if (instance == null) instance = new CameraCaptureManager(ctx);
        return instance;
    }

    public interface ErrorCallback { void onError(String message); }

    public void init(@NonNull LifecycleOwner owner, @NonNull Runnable onReady, @NonNull ErrorCallback onError) {
        if (initialized) { onReady.run(); return; }
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(appContext);
        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setFlashMode(ImageCapture.FLASH_MODE_AUTO)
                        .build();
                CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;
                cameraProvider.unbindAll();
                camera = cameraProvider.bindToLifecycle(owner, cameraSelector, imageCapture);
                initialized = true;
                onReady.run();
            } catch (ExecutionException | InterruptedException e) {
                onError.onError("Erro init CameraX: " + e.getMessage());
            } catch (Exception e) {
                onError.onError("Falha CameraX: " + e.getMessage());
            }
        }, ContextCompat.getMainExecutor(appContext));
    }

    public void captureJpeg(CaptureCallback cb) {
        if (!initialized || imageCapture == null || camera == null) {
            cb.onError("Camera não inicializada");
            return;
        }
        try {
            File out = File.createTempFile("rfid_photo_", ".jpg", appContext.getCacheDir());
            ImageCapture.OutputFileOptions options = new ImageCapture.OutputFileOptions.Builder(out).build();

            MeteringPointFactory factory = new SurfaceOrientedMeteringPointFactory(1f, 1f);
            MeteringPoint point = factory.createPoint(0.5f, 0.5f);
            FocusMeteringAction action = new FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF)
                    .setAutoCancelDuration(2, java.util.concurrent.TimeUnit.SECONDS)
                    .build();
            com.google.common.util.concurrent.ListenableFuture<androidx.camera.core.FocusMeteringResult> fut = camera.getCameraControl().startFocusAndMetering(action);
            fut.addListener(() -> {
                imageCapture.takePicture(options, cameraExecutor, new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults outputFileResults) {
                        try {
                            byte[] data = readAll(out);
                            // cleanup temp file
                            // noinspection ResultOfMethodCallIgnored
                            out.delete();
                            cb.onCaptured(data);
                        } catch (IOException e) {
                            cb.onError("Erro lendo arquivo: " + e.getMessage());
                        }
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException exception) {
                        cb.onError("Erro capture: " + exception.getMessage());
                    }
                });
            }, ContextCompat.getMainExecutor(appContext));
        } catch (IOException e) {
            cb.onError("Erro criar arquivo temp: " + e.getMessage());
        }
    }

    private static byte[] readAll(File f) throws IOException {
        try (FileInputStream fis = new FileInputStream(f)) {
            byte[] buf = new byte[(int) f.length()];
            int read = 0;
            while (read < buf.length) {
                int r = fis.read(buf, read, buf.length - read);
                if (r <= 0) break;
                read += r;
            }
            return buf;
        }
    }
}
