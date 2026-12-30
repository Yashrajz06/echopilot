package dev.echopilot;

import java.nio.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;

/** Calls the very same JNI symbol as the app, with assets extracted from the built APK. */
public final class TinySpeech {
    private native byte[] decode(String model, String vad, String language, float[] audio);
    public static void main(String[] args) throws Exception {
        System.load(args[0]);
        TinySpeech bridge = new TinySpeech();
        for (String language : new String[]{"en","hi-Deva","mr-Deva","ur","ru","uk"}) {
            boolean indic = language.endsWith("-Deva") || language.equals("ur");
            String model = indic ? "hi-mr-ur.tzf" : "en-ru-uk.tzf";
            String fixture = switch(language) {
                case "en" -> "voice";
                case "hi-Deva" -> "hi";
                case "mr-Deva" -> "mr";
                default -> "";
            };
            float[] audio = new float[16000];
            if (!fixture.isEmpty()) {
                byte[] bytes = Files.readAllBytes(Path.of(args[1],fixture+".f32"));
                audio = new float[bytes.length/4];
                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(audio);
            }
            byte[] result = bridge.decode(model,"silero_vad.onnx",language,audio);
            if (result == null) throw new AssertionError("Failed to load "+language);
            String text = new String(result,StandardCharsets.UTF_8);
            boolean ok = switch(language) {
                case "en" -> text.contains("Open") && text.contains("settings");
                case "hi-Deva" -> text.contains("सेटिंग्स") && text.contains("खोलो");
                case "mr-Deva" -> text.contains("सर्वात") && text.contains("स्वस्त");
                default -> text.isBlank();
            };
            if(!ok) throw new AssertionError(language+" "+text);
            System.out.println("PASS "+language+(fixture.isEmpty()?" (silence and decoder load)":" "+text.trim()));
        }
    }
}
