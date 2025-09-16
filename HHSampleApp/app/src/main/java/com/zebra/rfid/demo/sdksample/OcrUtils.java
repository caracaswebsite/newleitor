package com.zebra.rfid.demo.sdksample;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import com.google.android.gms.tasks.OnFailureListener;
import com.google.android.gms.tasks.OnSuccessListener;
import com.google.android.gms.tasks.Task;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class OcrUtils {

    public interface OcrCallback {
        void onResult(String bibNumber);
        void onError(String error);
    }

    public static void extractBibFromJpegBytes(Context ctx, byte[] jpegBytes, OcrCallback cb) {
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888;
            Bitmap bmp = BitmapFactory.decodeByteArray(jpegBytes, 0, jpegBytes.length, opts);
            if (bmp == null) { cb.onError("Falha ao decodificar imagem"); return; }
            InputImage image = InputImage.fromBitmap(bmp, 0);
            com.google.mlkit.vision.text.TextRecognizer recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
            Task<Text> task = recognizer.process(image)
                    .addOnSuccessListener(new OnSuccessListener<Text>() {
                        @Override
                        public void onSuccess(Text text) {
                            String all = text.getText();
                            String bib = pickBestNumber(all);
                            cb.onResult(bib);
                        }
                    })
                    .addOnFailureListener(new OnFailureListener() {
                        @Override
                        public void onFailure(Exception e) {
                            cb.onError("OCR falhou: " + e.getMessage());
                        }
                    });
        } catch (Exception e) {
            cb.onError("Erro OCR: " + e.getMessage());
        }
    }

    private static String pickBestNumber(String text) {
        if (text == null) return null;
        Pattern p = Pattern.compile("\\b(\\d{2,6})\\b");
        Matcher m = p.matcher(text);
        List<String> nums = new ArrayList<>();
        while (m.find()) nums.add(m.group(1));
        if (nums.isEmpty()) return null;
        Collections.sort(nums, new Comparator<String>() {
            @Override
            public int compare(String a, String b) {
                int la = a.length(), lb = b.length();
                if (la != lb) return Integer.compare(lb, la); // desc por tamanho
                return a.compareTo(b);
            }
        });
        // Preferir 3-5 dígitos se existir
        for (String n : nums) {
            int l = n.length();
            if (l >= 3 && l <= 5) return n;
        }
        return nums.get(0);
    }
}
