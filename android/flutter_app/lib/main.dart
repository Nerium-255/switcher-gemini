import 'dart:async';
import 'voice.dart';
import 'dart:typed_data';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';
import 'package:flutter_reactive_ble/flutter_reactive_ble.dart';
import 'package:shared_preferences/shared_preferences.dart';
import 'package:permission_handler/permission_handler.dart';

const MethodChannel _widgetChannel = MethodChannel('com.example.switcher_local/widget');

// Notifier used to show processing overlay when the app is invoked by a widget
final ValueNotifier<bool> widgetProcessing = ValueNotifier<bool>(false);

void main() {
  runZonedGuarded<Future<void>>(() async {
    WidgetsFlutterBinding.ensureInitialized();
    // Install the platform channel handler after bindings are initialized
    _widgetChannel.setMethodCallHandler(_handleWidgetAction);

    // Capture Flutter framework errors and forward to zone handler
    FlutterError.onError = (FlutterErrorDetails details) {
      Zone.current.handleUncaughtError(details.exception, details.stack ?? StackTrace.current);
    };

    runApp(const MyApp());

  }, (error, stack) async {
    // Save last error to SharedPreferences for postmortem
    try {
      final sp = await SharedPreferences.getInstance();
      final msg = '${DateTime.now().toIso8601String()}\n$error\n$stack';
      await sp.setString('last_error', msg);
    } catch (e) {
      // ignore
    }
    // Also print so it's visible in logcat
    print('Uncaught error: $error');
    print(stack);
  });
}

Future<void> Function()? voiceRequest;
bool manualBusy = false;

Future<dynamic> _handleWidgetAction(MethodCall call) async {
  if (call.method == 'voice') {
    await voiceRequest?.call();
    return true;
  }
  if (manualBusy || call.method != 'widgetAction') return false;
  final action = call.arguments;
  if (action is! String || !RegExp(r'^[12]_(on|off)$').hasMatch(action)) return false;
  final parts = action.split('_');
  widgetProcessing.value = true;
  try {
    final success = await _executeWidgetAction(int.parse(parts[0]), parts[1]);
    if (!success) {
      final sp = await SharedPreferences.getInstance();
      await sp.setString('last_error', '조명 제어 실패: 기기 등록, 블루투스 권한 및 연결 범위를 확인하세요.');
    }
    return success;
  } finally {
    widgetProcessing.value = false;
  }
}

Future<bool> _executeWidgetAction(int switchIndex, String action) async {
  final sp = await SharedPreferences.getInstance();
  final mac = sp.getString('mac') ?? '';
  final deviceType = sp.getInt('type') ?? 2;
  final invert = sp.getBool('invert') ?? false;
  
  if (mac.isEmpty || (switchIndex == 2 && deviceType == 1)) return false;
  
  String finalAction = action;
  if (invert) {
    finalAction = (action == 'on') ? 'off' : 'on';
  }
  
  final flutterReactiveBle = FlutterReactiveBle();
  final res = await _writeWithRetriesBackground(flutterReactiveBle, mac, switchIndex, finalAction, retries: 3);
  return res;
}

Future<bool> _writeWithRetriesBackground(FlutterReactiveBle ble, String deviceId, int switchIndex, String action, {int retries = 3}) async {
  final serviceId = Uuid.parse(SERVICE_UUID);
  final charIdConst = Uuid.parse(CHAR_UUID);
  final data = Uint8List.fromList((switchIndex == 1)
      ? (action == 'on' ? ON_KEY1 : OFF_KEY1)
      : (action == 'on' ? ON_KEY2 : OFF_KEY2));

  for (int i = 0; i < retries; i++) {
    StreamSubscription<ConnectionStateUpdate>? connSub;
    try {
      final connStream = ble.connectToDevice(id: deviceId, connectionTimeout: const Duration(seconds: 5));
      final completer = Completer<ConnectionStateUpdate>();
      connSub = connStream.listen((update) {
        if (!completer.isCompleted) {
          if (update.connectionState == DeviceConnectionState.connected) {
            completer.complete(update);
          } else if (update.connectionState == DeviceConnectionState.disconnected) {
            completer.completeError(Exception('Device disconnected'));
          }
        }
      }, onError: (err) {
        if (!completer.isCompleted) completer.completeError(err);
      });
      
      try {
        await completer.future.timeout(const Duration(seconds: 6));
      } catch (e) {
        try { await connSub?.cancel(); } catch (_) {}
        rethrow;
      }
      
      await Future.delayed(const Duration(milliseconds: 200));
      
      final characteristic = QualifiedCharacteristic(
        serviceId: serviceId,
        characteristicId: charIdConst,
        deviceId: deviceId,
      );

      try {
        await ble.writeCharacteristicWithResponse(characteristic, value: data);
        await Future.delayed(const Duration(milliseconds: 300));
        await connSub?.cancel();
        return true;
      } catch (e) {
        try {
          await ble.writeCharacteristicWithoutResponse(characteristic, value: data);
          await Future.delayed(const Duration(milliseconds: 300));
          await connSub?.cancel();
          return true;
        } catch (e2) {
          throw Exception('Write failed');
        }
      }
    } catch (e) {
      try { await connSub?.cancel(); } catch (_) {}
      if (i < retries - 1) {
        await Future.delayed(const Duration(milliseconds: 500));
        continue;
      }
    }
  }
  return false;
}

const String SERVICE_UUID = '0000150b-0000-1000-8000-00805f9b34fb';
const String CHAR_UUID = '000015ba-0000-1000-8000-00805f9b34fb';

// command bytes (match pyswitcherio)
final List<int> ON_KEY1 = [0x00];
final List<int> OFF_KEY1 = [0x01];
final List<int> ON_KEY2 = [0x05];
final List<int> OFF_KEY2 = [0x03];

class MyApp extends StatelessWidget {
  const MyApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: 'I/O 스위처 로컬',
      theme: ThemeData(
        primarySwatch: Colors.deepPurple,
        useMaterial3: true,
        cardTheme: CardThemeData(
          elevation: 2,
          shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(12)),
        ),
        elevatedButtonTheme: ElevatedButtonThemeData(
          style: ElevatedButton.styleFrom(
            padding: const EdgeInsets.symmetric(horizontal: 24, vertical: 12),
            shape: RoundedRectangleBorder(borderRadius: BorderRadius.circular(8)),
          ),
        ),
      ),
      home: const HomePage(),
    );
  }
}

class HomePage extends StatefulWidget {
  const HomePage({super.key});

  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  late final VoidCallback _widgetListener;
  final flutterReactiveBle = FlutterReactiveBle();
  final _macController = TextEditingController();
  int deviceType = 2; // 1 or 2
  bool invert = false;
  String status = '';
  StreamSubscription<DiscoveredDevice>? _scanSub;
  List<DiscoveredDevice> _scanResults = [];
  bool _scanning = false;

  @override
  void initState() {
    super.initState();
    // Update UI when widget-triggered processing starts/stops
    _widgetListener = () => setState(() {});
    widgetProcessing.addListener(_widgetListener);
    voiceRequest = _listen;
    WidgetsBinding.instance.addPostFrameCallback((_) async {
      await _loadSettings();
      if (!mounted) return;
      final automatic = await _widgetChannel.invokeMethod<bool>('ready');
      if (mounted && automatic == true) await _listen();
    });
  }

  @override
  void dispose() {
    voiceRequest = null;
    widgetProcessing.removeListener(_widgetListener);
    _scanSub?.cancel();
    _macController.dispose();
    super.dispose();
  }

  Future<void> _loadSettings() async {
    final sp = await SharedPreferences.getInstance();
    setState(() {
      _macController.text = sp.getString('mac') ?? '';
      deviceType = sp.getInt('type') ?? 2;
      invert = sp.getBool('invert') ?? false;
    });

    // If there was a previous uncaught error, show it for debugging
    final lastError = sp.getString('last_error');
    if (lastError != null && lastError.isNotEmpty) {
      WidgetsBinding.instance.addPostFrameCallback((_) async {
        await showDialog<void>(
          context: context,
          builder: (c) => AlertDialog(
            title: const Text('앱 오류가 발생했습니다'),
            content: SingleChildScrollView(child: Text(lastError, style: const TextStyle(fontSize: 12))),
            actions: [
              TextButton(onPressed: () => Navigator.of(c).pop(), child: const Text('닫기'))
            ],
          ),
        );
        // Clear stored last error so it won't show again
        try {
          await sp.remove('last_error');
        } catch (_) {}
      });
    }
  }

  Future<void> _saveSettings() async {
    final sp = await SharedPreferences.getInstance();
    await sp.setString('mac', _macController.text.trim());
    await sp.setInt('type', deviceType);
    await sp.setBool('invert', invert);
    setState(() => status = '설정 저장됨');
  }

  Future<void> _requestPermissions() async {
    // For Android 12+, request BLUETOOTH_SCAN and BLUETOOTH_CONNECT
    final Map<Permission, PermissionStatus> statuses = await [
      Permission.bluetooth,
      Permission.bluetoothScan,
      Permission.bluetoothConnect,
      Permission.locationWhenInUse,
    ].request();
    // proceed regardless; individual devices might still fail due to denied perms
  }

  Future<void> _findDevices() async {
    await _requestPermissions();
    setState(() {
      _scanResults = [];
      _scanning = true;
    });
    _scanSub = flutterReactiveBle.scanForDevices(withServices: []).listen((device) {
      if ((device.name ?? '').contains('SWITCHER_M')) {
        setState(() {
          if (!_scanResults.any((d) => d.id == device.id)) {
            _scanResults.add(device);
          }
        });
      }
    }, onError: (e) {
      setState(() {
        _scanning = false;
        status = '스캔 에러: $e';
      });
    });
    // stop scan after timeout
    Future.delayed(const Duration(seconds: 5), () async {
      await _scanSub?.cancel();
      _scanSub = null;
      setState(() => _scanning = false);
      _showScanDialog();
    });
  }

  void _showScanDialog() {
    showDialog<void>(
      context: context,
      builder: (ctx) => AlertDialog(
        title: const Text('SWITCHER_M devices'),
        content: SizedBox(
          width: double.maxFinite,
          height: 300,
          child: _scanResults.isEmpty
              ? const Text('No SWITCHER_M devices found')
              : ListView.builder(
                  itemCount: _scanResults.length,
                  itemBuilder: (c, i) {
                    final d = _scanResults[i];
                    return ListTile(
                      title: Text(d.name ?? '<unknown>'),
                      subtitle: Text(d.id),
                      trailing: Row(mainAxisSize: MainAxisSize.min, children: [
                        IconButton(
                          icon: const Icon(Icons.copy),
                          onPressed: () async {
                            await Clipboard.setData(ClipboardData(text: d.id));
                            Navigator.of(context).pop();
                            setState(() => status = 'MAC 복사됨: ${d.id}');
                          },
                        ),
                        TextButton(
                          child: const Text('Use'),
                          onPressed: () async {
                            _macController.text = d.id;
                            await _saveSettings();
                            Navigator.of(context).pop();
                          },
                        ),
                      ]),
                    );
                  },
                ),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.of(ctx).pop(), child: const Text('Close'))
        ],
      ),
    );
  }

  bool _listening = false;

  void _notice(String message) {
    if (!mounted) return;
    setState(() => status = message);
    ScaffoldMessenger.of(context)
      ..hideCurrentSnackBar()
      ..showSnackBar(SnackBar(content: Text(message)));
  }

  Future<void> _listen() async {
    if (!mounted || _listening || !_buttonsEnabled || _scanning || widgetProcessing.value) return;
    if (_macController.text.trim().isEmpty) {
      _notice('먼저 스위처를 등록하고 저장해 주세요.');
      return;
    }
    setState(() => _listening = true);
    try {
      final words = await _widgetChannel.invokeMethod<String>('listen');
      if (!mounted || widgetProcessing.value || !_buttonsEnabled) return;
      if (words == null) {
        _notice('음성 입력이 취소되었습니다.');
        return;
      }
      final command = parseVoice(words);
      if (command == null) {
        _notice('“$words” 인식 실패 · “불 켜 줘”처럼 말씀해 주세요.');
        return;
      }
      if (command.$1 > deviceType) {
        _notice('1구 모드에서는 2번을 제어할 수 없습니다.');
        return;
      }
      final label = command.$2 == 'on' ? '켜기' : '끄기';
      _notice('${command.$1}번 $label 요청');
      await _onAction(command.$1, command.$2);
    } on PlatformException catch (error) {
      _notice(error.message ?? '음성 인식 앱을 확인해 주세요.');
    } finally {
      if (mounted) setState(() => _listening = false);
    }
  }

  Future<void> _onAction(int switchIndex, String action) async {
    final mac = _macController.text.trim();
    if (mac.isEmpty) {
      _showAlert('MAC 주소를 입력하고 저장하세요.');
      return;
    }
    if (manualBusy || widgetProcessing.value || _scanning) return;
    // apply invert
    if (invert) {
      action = (action == 'on') ? 'off' : 'on';
    }
    setState(() => status = '작업 중...');
    _setButtonsEnabled(false);
    manualBusy = true;
    try {
    final success = await _writeWithRetries(mac, switchIndex, action, retries: 5);
    if (success) {
      _notice('$switchIndex번 명령 전송 완료');
      // per requirement: no explicit success dialog
    } else {
      setState(() => status = '실패');
      _showAlert('스위쳐 통신 실패..');
    }
    } finally {
      manualBusy = false;
      if (mounted) _setButtonsEnabled(true);
    }
  }

  void _setButtonsEnabled(bool enabled) {
    // rebuild will reflect button enabled state via a member
    setState(() => _buttonsEnabled = enabled);
  }

  bool _buttonsEnabled = true;

  Future<bool> _writeWithRetries(String deviceId, int switchIndex, String action, {int retries = 5}) async {
    final serviceId = Uuid.parse(SERVICE_UUID);
    final charIdConst = Uuid.parse(CHAR_UUID);
    final data = Uint8List.fromList((switchIndex == 1)
        ? (action == 'on' ? ON_KEY1 : OFF_KEY1)
        : (action == 'on' ? ON_KEY2 : OFF_KEY2));

    for (int i = 0; i < retries; i++) {
      StreamSubscription<ConnectionStateUpdate>? connSub;
      try {
        setState(() => status = '연결 시도 중... (시도 ${i + 1}/$retries)');
        final connStream = flutterReactiveBle.connectToDevice(id: deviceId, connectionTimeout: const Duration(seconds: 6));
        // Subscribe once and wait for connected state using a Completer to avoid double-listen errors
        final completer = Completer<ConnectionStateUpdate>();
        connSub = connStream.listen((update) {
          if (!completer.isCompleted) {
            if (update.connectionState == DeviceConnectionState.connected) {
              completer.complete(update);
            } else if (update.connectionState == DeviceConnectionState.disconnected) {
              completer.completeError(Exception('Device disconnected before connection'));
            }
          }
        }, onError: (err) {
          if (!completer.isCompleted) completer.completeError(err);
        });
        // Wait for connected state with timeout
        try {
          await completer.future.timeout(const Duration(seconds: 8));
        } catch (e) {
          // ensure subscription cancelled on timeout/error
          try {
            await connSub?.cancel();
          } catch (_) {}
          rethrow;
        }
        // Optional short delay to let device initialize
        await Future.delayed(const Duration(milliseconds: 300));

        setState(() => status = '연결됨 - 서비스 탐색 중...');
        // Discover services and pick characteristic
        List<DiscoveredService> services = await flutterReactiveBle.discoverServices(deviceId);
        String? targetCharId;
        for (final s in services) {
          if (s.serviceId == serviceId) {
            // prefer explicit CHAR_UUID if present
            if (s.characteristics.isNotEmpty) {
              final exact = s.characteristics.firstWhere((c) => c.characteristicId == charIdConst, orElse: () => s.characteristics.last);
              targetCharId = exact.characteristicId.toString();
              break;
            }
          }
        }
        // fallback to constant char id
        if (targetCharId == null) {
          targetCharId = CHAR_UUID;
        }

        final characteristic = QualifiedCharacteristic(
          serviceId: serviceId,
          characteristicId: Uuid.parse(targetCharId),
          deviceId: deviceId,
        );

        setState(() => status = '쓰기중...');
        // Try write with response first
        try {
          await flutterReactiveBle.writeCharacteristicWithResponse(characteristic, value: data);
          // success
          await Future.delayed(const Duration(milliseconds: 500));
          await connSub?.cancel();
          return true;
        } catch (e) {
          // try without response
          try {
            await flutterReactiveBle.writeCharacteristicWithoutResponse(characteristic, value: data);
            await Future.delayed(const Duration(milliseconds: 500));
            await connSub?.cancel();
            return true;
          } catch (e2) {
            // both failed - throw to outer retry logic
            throw Exception('Write failed (withResponse: $e, withoutResponse: $e2)');
          }
        }
      } catch (e) {
        setState(() => status = '스위쳐 연결 실패. 다시 시도 남은 횟수 ${retries - i - 1} - 에러: $e');
        try {
          await connSub?.cancel();
        } catch (_) {}
        await Future.delayed(const Duration(seconds: 1));
        continue;
      }
    }
    // final failure
    setState(() => status = '스위쳐 통신 실패..');
    return false;
  }

  void _showAlert(String msg) {
    showDialog<void>(context: context, builder: (c) => AlertDialog(title: const Text('실패'), content: Text(msg), actions: [TextButton(onPressed: () => Navigator.of(c).pop(), child: const Text('OK'))]));
  }


  @override
  Widget build(BuildContext context) {
    return Stack(
      children: [
        Scaffold(
          appBar: AppBar(
            title: const Text('I/O 스위처 로컬'),
            centerTitle: true,
            elevation: 0,
          ),
          body: SingleChildScrollView(
            padding: const EdgeInsets.all(16.0),
            child: Column(crossAxisAlignment: CrossAxisAlignment.stretch, children: [
              FilledButton.icon(
                onPressed: _buttonsEnabled && !_listening && !_scanning && !widgetProcessing.value ? _listen : null,
                icon: const Icon(Icons.mic),
                label: Text(_listening ? '음성 인식 중…' : '음성으로 제어'),
              ),
              const SizedBox(height: 6),
              Text(deviceType == 2 ? '“불 켜 줘”는 1번  ·  “2번 불 꺼 줘”는 2번' : '“불 켜 줘”  ·  “불 꺼 줘”', textAlign: TextAlign.center),
              const SizedBox(height: 10),
              // MAC 주소 설정 카드
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(16.0),
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    const Text('기기 설정', style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold)),
                    const SizedBox(height: 12),
                    TextField(
                      controller: _macController,
                      decoration: const InputDecoration(
                        labelText: 'MAC 주소',
                        border: OutlineInputBorder(),
                        prefixIcon: Icon(Icons.bluetooth),
                      ),
                    ),
                    const SizedBox(height: 12),
                    Row(children: [
                      Expanded(
                        child: ElevatedButton.icon(
                          onPressed: _saveSettings,
                          icon: const Icon(Icons.save),
                          label: const Text('저장'),
                          style: ElevatedButton.styleFrom(backgroundColor: Colors.green),
                        ),
                      ),
                      const SizedBox(width: 8),
                      Expanded(
                        child: ElevatedButton.icon(
                          onPressed: _scanning ? null : _findDevices,
                          icon: _scanning ? const SizedBox(width: 16, height: 16, child: CircularProgressIndicator(strokeWidth: 2, color: Colors.white)) : const Icon(Icons.search),
                          label: const Text('찾기'),
                          style: ElevatedButton.styleFrom(backgroundColor: Colors.blueAccent),
                        ),
                      ),
                    ]),
                  ]),
                ),
              ),
              const SizedBox(height: 16),
              // 옵션 설정 카드
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(16.0),
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    const Text('옵션', style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold)),
                    const SizedBox(height: 8),
                    Row(mainAxisAlignment: MainAxisAlignment.spaceBetween, children: [
                      Row(children: [
                        const Icon(Icons.electrical_services, size: 20),
                        const SizedBox(width: 8),
                        const Text('스위치 개수'),
                        const SizedBox(width: 12),
                        DropdownButton<int>(
                          value: deviceType,
                          items: const [
                            DropdownMenuItem(value: 1, child: Text('1구')),
                            DropdownMenuItem(value: 2, child: Text('2구')),
                          ],
                          onChanged: (v) async {
                            if (v != null) setState(() => deviceType = v);
                            await _saveSettings();
                          },
                        ),
                      ]),
                      Row(children: [
                        const Text('ON/OFF 반전'),
                        Switch(
                          value: invert,
                          onChanged: (v) async {
                            setState(() => invert = v);
                            await _saveSettings();
                          },
                        ),
                      ]),
                    ]),
                  ]),
                ),
              ),
              const SizedBox(height: 16),
              // 제어 버튼 카드
              Card(
                child: Padding(
                  padding: const EdgeInsets.all(16.0),
                  child: Column(crossAxisAlignment: CrossAxisAlignment.start, children: [
                    const Text('스위치 제어', style: TextStyle(fontSize: 18, fontWeight: FontWeight.bold)),
                    const SizedBox(height: 16),
                    // 스위치1 버튼
                    Row(children: [
                      Expanded(
                        child: ElevatedButton.icon(
                          onPressed: _buttonsEnabled ? () => _onAction(1, 'on') : null,
                          icon: const Icon(Icons.power_settings_new),
                          label: const Text('스위치1 ON'),
                          style: ElevatedButton.styleFrom(
                            backgroundColor: Colors.orange,
                            foregroundColor: Colors.white,
                            minimumSize: const Size(0, 50),
                          ),
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: ElevatedButton.icon(
                          onPressed: _buttonsEnabled ? () => _onAction(1, 'off') : null,
                          icon: const Icon(Icons.power_off),
                          label: const Text('스위치1 OFF'),
                          style: ElevatedButton.styleFrom(
                            backgroundColor: Colors.grey[700],
                            foregroundColor: Colors.white,
                            minimumSize: const Size(0, 50),
                          ),
                        ),
                      ),
                    ]),
                    // 스위치2 버튼 (2구일 때만)
                    if (deviceType == 2) ...[
                      const SizedBox(height: 12),
                      const Divider(),
                      const SizedBox(height: 12),
                      Row(children: [
                        Expanded(
                          child: ElevatedButton.icon(
                            onPressed: _buttonsEnabled ? () => _onAction(2, 'on') : null,
                            icon: const Icon(Icons.power_settings_new),
                            label: const Text('스위치2 ON'),
                            style: ElevatedButton.styleFrom(
                              backgroundColor: Colors.teal,
                              foregroundColor: Colors.white,
                              minimumSize: const Size(0, 50),
                            ),
                          ),
                        ),
                        const SizedBox(width: 12),
                        Expanded(
                          child: ElevatedButton.icon(
                            onPressed: _buttonsEnabled ? () => _onAction(2, 'off') : null,
                            icon: const Icon(Icons.power_off),
                            label: const Text('스위치2 OFF'),
                            style: ElevatedButton.styleFrom(
                              backgroundColor: Colors.grey[700],
                              foregroundColor: Colors.white,
                              minimumSize: const Size(0, 50),
                            ),
                          ),
                        ),
                      ]),
                    ],
                  ]),
                ),
              ),
              const SizedBox(height: 16),
              // 상태 표시 카드
              Card(
                color: status.contains('실패') || status.contains('에러') ? Colors.red[50] : status.contains('성공') ? Colors.green[50] : Colors.blue[50],
                child: Padding(
                  padding: const EdgeInsets.all(16.0),
                  child: Row(children: [
                    Icon(
                      status.contains('실패') || status.contains('에러') ? Icons.error_outline : status.contains('성공') ? Icons.check_circle_outline : Icons.info_outline,
                      color: status.contains('실패') || status.contains('에러') ? Colors.red : status.contains('성공') ? Colors.green : Colors.blue,
                    ),
                    const SizedBox(width: 12),
                    Expanded(
                      child: Text(
                        status.isEmpty ? '대기 중...' : status,
                        style: TextStyle(
                          fontSize: 14,
                          color: status.contains('실패') || status.contains('에러') ? Colors.red[900] : status.contains('성공') ? Colors.green[900] : Colors.blue[900],
                        ),
                      ),
                    ),
                  ]),
                ),
              ),
            ]),
          ),
        ),
        if (widgetProcessing.value)
          Positioned.fill(
            child: Container(
              color: Colors.black54,
              child: Center(
                child: Column(mainAxisSize: MainAxisSize.min, children: const [
                  CircularProgressIndicator(),
                  SizedBox(height: 12),
                  Text('처리 중...', style: TextStyle(color: Colors.white)),
                ]),
              ),
            ),
          ),
      ],
    );
  }
}
