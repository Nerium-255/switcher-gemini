package com.example.switcher_local;

import android.content.Intent;
import android.os.Bundle;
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

    @Override
    public void configureFlutterEngine(FlutterEngine engine) {
        super.configureFlutterEngine(engine);
        channel = new MethodChannel(engine.getDartExecutor().getBinaryMessenger(), CHANNEL);
        channel.setMethodCallHandler((call, result) -> {
            if ("ready".equals(call.method)) {
                dartReady = true;
                result.success(null);
                dispatch();
            } else {
                result.notImplemented();
            }
        });
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (state == null) handleIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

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
            }
            @Override public void error(String code, String message, Object details) { busy = false; dispatch(); }
            @Override public void notImplemented() { busy = false; dispatch(); }
        });
    }
}
