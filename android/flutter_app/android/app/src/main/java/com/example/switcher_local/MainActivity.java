package com.example.switcher_local;

import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.ArrayDeque;
import io.flutter.embedding.android.FlutterActivity;
import io.flutter.embedding.engine.FlutterEngine;
import io.flutter.plugin.common.MethodChannel;

public class MainActivity extends FlutterActivity {
    private static final String CHANNEL = "com.example.switcher_local/widget";
    private final ArrayDeque<String> pending = new ArrayDeque<>();
    private MethodChannel channel;
    private boolean dartReady;
    private boolean busy;
    private static final int SPEECH = 4512;
    private MethodChannel.Result listening;

    private void listen(MethodChannel.Result result) {
        if (listening != null || busy) {
            result.error("busy", "이미 처리 중입니다.", null);
            return;
        }
        Intent speech = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "불 켜 줘  ·  2번 불 꺼 줘");
        listening = result;
        try {
            startActivityForResult(speech, SPEECH);
        } catch (RuntimeException ex) {
            listening = null;
            result.error("missing", "휴대폰의 음성 인식 앱과 마이크 권한을 확인하세요.", null);
        }
    }

    @Override
    public void onActivityResult(int request, int status, Intent data) {
        super.onActivityResult(request, status, data);
        if (request != SPEECH || listening == null) return;
        MethodChannel.Result result = listening;
        listening = null;
        ArrayList<String> words = status == RESULT_OK && data != null
            ? data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) : null;
        result.success(words == null || words.isEmpty() ? null : words.get(0));
    }

    @Override
    public void configureFlutterEngine(FlutterEngine engine) {
        super.configureFlutterEngine(engine);
        channel = new MethodChannel(engine.getDartExecutor().getBinaryMessenger(), CHANNEL);
        channel.setMethodCallHandler((call, result) -> {
            if ("ready".equals(call.method)) {
                dartReady = true;
                result.success("voice".equals(launcherCommand()) && !voiceStarted);
                voiceStarted = true;
                dispatch();
            } else if ("listen".equals(call.method)) {
                listen(result);
            } else {
                result.notImplemented();
            }
        });
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        voiceStarted = state != null;
        if (state == null) handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (dartReady && "voice".equals(launcherCommand())) channel.invokeMethod("voice", null);
        else handleIntent(intent);
    }

    private boolean voiceStarted;
    protected String launcherCommand() { return null; }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String command = null;
        if (Intent.ACTION_MAIN.equals(intent.getAction())) {
            command = launcherCommand();
        } else if ("WIDGET_ACTION".equals(intent.getAction())) {
            command = intent.getStringExtra("switch") + "_" + intent.getStringExtra("action");
        }
        if (command != null && command.matches("[12]_(on|off)")) {
            pending.add(command);
            dispatch();
        }
    }

    private void dispatch() {
        if (!dartReady || busy || pending.isEmpty() || channel == null || isFinishing()) return;
        busy = true;
        channel.invokeMethod("widgetAction", pending.remove(), new MethodChannel.Result() {
            @Override public void success(Object value) {
                busy = false;
                if (!pending.isEmpty()) dispatch();
                else if (Boolean.TRUE.equals(value)) finish();
                else Toast.makeText(MainActivity.this, "전송 실패 · 등록 정보와 블루투스를 확인하세요.", Toast.LENGTH_LONG).show();
            }
            @Override public void error(String code, String message, Object details) { busy = false; dispatch(); }
            @Override public void notImplemented() { busy = false; dispatch(); }
        });
    }
}
