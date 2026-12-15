package kr.switcher.remote;
import java.util.regex.*;
class Command {
    static int parse(String raw) {
        if (raw == null) return 0;
        Matcher m = Pattern.compile("^(?:스위처|스위쳐)?(?:내방|방)?(?:(1|2|일|이|첫|두)(?:번|구|번째))?(?:(?:불|조명|전등|스위치|등)(?:을|를)?)?(켜|꺼)(?:줘요?|주세요|기|라|줘봐|줄래)?$").matcher(raw.replaceAll("\\s+","").replaceAll("[.!]+$",""));
        if (!m.matches()) return 0;
        String n=m.group(1);
        int num="2".equals(n)||"두".equals(n)||"이".equals(n)?2:1;
        return "켜".equals(m.group(2))?num:-num;
    }
}
