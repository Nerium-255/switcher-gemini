package kr.switcher.remote;
class Test {
    public static void main(String[] args) {
        if (Command.parse("불 켜 줘") != 1) throw new AssertionError("불 켜 줘");
        if (Command.parse("방 불 꺼줘.") != -1) throw new AssertionError("방 불 꺼줘.");
        if (Command.parse("전등을 켜주세요") != 1) throw new AssertionError("전등을 켜주세요");
        if (Command.parse("일 번 켜") != 1) throw new AssertionError("일 번 켜");
        if (Command.parse("두 번째 조명 꺼 줘") != -2) throw new AssertionError("두 번째 조명 꺼 줘");
        if (Command.parse("2번 불 켜줘") != 2) throw new AssertionError("2번 불 켜줘");
        if (Command.parse("이 번 꺼") != -2) throw new AssertionError("이 번 꺼");
        if (Command.parse("불 켜지 마") != 0) throw new AssertionError("불 켜지 마");
        if (Command.parse("불 꺼줘 켜줘") != 0) throw new AssertionError("불 꺼줘 켜줘");
        if (Command.parse("3번 켜") != 0) throw new AssertionError("3번 켜");
        if (Command.parse("켜지마") != 0) throw new AssertionError("켜지마");
        if (Command.parse("") != 0) throw new AssertionError("");
        if (Command.parse("안 켜 줘") != 0) throw new AssertionError("안 켜 줘");
        if (Command.parse("다 꺼줘") != 0) throw new AssertionError("다 꺼줘");
        System.out.println("14 tests passed");
    }
}
