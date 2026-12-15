import '../lib/voice.dart';

void main() {
  const examples = <String, (int, String)?>{
    '불 켜 줘': (1,'on'), '방 불 꺼줘.': (1,'off'), '전등을 켜주세요': (1,'on'),
    '일 번 켜': (1,'on'), '두 번째 조명 꺼 줘': (2,'off'), '2번 불 켜줘': (2,'on'),
    '이 번 꺼': (2,'off'), '불 켜지 마': null, '불 꺼줘 켜줘': null,
    '3번 켜': null, '켜지마': null, '': null, '안 켜 줘': null, '다 꺼줘': null,
  };
  for (final e in examples.entries) {
    if (parseVoice(e.key) != e.value) throw StateError(e.key);
  }
  print('Passed ${examples.length} voice tests');
}
