package kr.switcher.nest;

final class Retry {
    static final int LIMIT = 3;
    static final long BUDGET = 12000;
    static int delay(int count, int status, boolean writing, long elapsed) {
        if (writing || count >= LIMIT || (status != 133 && status != -1 && status != 8 && status != 62)) return -1;
        int wait = 400 << count;
        return elapsed + wait + 1500 <= BUDGET ? wait : -1;
    }
    static boolean restore(boolean wanted,boolean sameBoot,boolean automatic){
        return wanted && (sameBoot || automatic);
    }
    static String prepend(String line,String previous) {
        String[] lines=(line+"\n"+previous).split("\n");
        return String.join("\n",java.util.Arrays.copyOf(lines,Math.min(100,lines.length)));
    }
}
