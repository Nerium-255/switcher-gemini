// Use only the top recognition result. Reject negation and compound commands.
(int, String)? parseVoice(String raw) {
  final text = raw.replaceAll(RegExp(r'\s+'), '').replaceAll(RegExp(r'[.!]+$'), '');
  final match = RegExp(
    r'^(?:스위처|스위쳐)?(?:내방|방)?'
    r'(?:(1|2|일|이|첫|두)(?:번|구|번째))?'
    r'(?:(?:불|조명|전등|스위치|등)(?:을|를)?)?'
    r'(켜|꺼)(?:줘요?|주세요|기|라|줘봐|줄래)?$'
  ).firstMatch(text);
  if (match == null) return null;
  final second = const ['2', '이', '두'].contains(match[1]);
  return (second ? 2 : 1, match[2] == '켜' ? 'on' : 'off');
}
