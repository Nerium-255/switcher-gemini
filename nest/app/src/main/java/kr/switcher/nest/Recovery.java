package kr.switcher.nest;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.provider.Settings;
import java.util.*;

public class Recovery extends JobService {
    static final int JOB=150;
    static int boot(Context c){return Settings.Global.getInt(c.getContentResolver(),Settings.Global.BOOT_COUNT,-1);}
    static void enable(Context c,boolean auto){
        Vault.prefs(c).edit().putBoolean("wanted",true).putBoolean("boot",auto)
            .putInt("bootAt",boot(c)).putLong("since",System.currentTimeMillis()).commit();
        schedule(c);
    }
    static void schedule(Context c){
        try{
            JobScheduler js=c.getSystemService(JobScheduler.class);
            if(js.getPendingJob(JOB)==null && js.schedule(new JobInfo.Builder(JOB,new ComponentName(c,Recovery.class))
                .setPeriodic(900000L).build())!=JobScheduler.RESULT_SUCCESS)Vault.record(c,"복구 점검 예약 실패");
        }catch(RuntimeException e){Vault.record(c,"복구 점검 예약 불가");}
    }
    static void stop(Context c,String reason){
        Vault.prefs(c).edit().putBoolean("wanted",false).commit();
        c.getSystemService(JobScheduler.class).cancel(JOB);
        Vault.record(c,reason);
    }
    static boolean allowed(Context c){
        SharedPreferences p=Vault.prefs(c);
        if(!p.getBoolean("wanted",false))return false;
        try{
            List<ApplicationExitInfo> exits=c.getSystemService(ActivityManager.class)
                .getHistoricalProcessExitReasons(null,0,1);
            if(!exits.isEmpty()){
                ApplicationExitInfo x=exits.get(0);
                long at=x.getTimestamp();
                if(at>=p.getLong("since",Long.MAX_VALUE) && at>p.getLong("seenExit",0)){
                    int r=x.getReason();
                    String why=switch(r){
                        case ApplicationExitInfo.REASON_USER_REQUESTED,ApplicationExitInfo.REASON_USER_STOPPED -> "사용자 중지";
                        case ApplicationExitInfo.REASON_LOW_MEMORY -> "메모리 부족";
                        case ApplicationExitInfo.REASON_CRASH,ApplicationExitInfo.REASON_CRASH_NATIVE -> "앱 오류";
                        case ApplicationExitInfo.REASON_ANR -> "앱 응답 없음";
                        default -> "시스템 코드 "+r;
                    };
                    Vault.record(c,"이전 프로세스 종료 "+android.text.format.DateFormat.format("MM/dd HH:mm:ss",at)+" · "+why);
                    p.edit().putLong("seenExit",at).apply();
                    if(r==ApplicationExitInfo.REASON_USER_REQUESTED||r==ApplicationExitInfo.REASON_USER_STOPPED){
                        stop(c,"자동 복구 해제 · 저장 후 연결 필요");return false;
                    }
                }
            }
        }catch(RuntimeException ignored){}
        return Retry.restore(p.getBoolean("wanted",false),p.getInt("bootAt",-2)==boot(c),p.getBoolean("boot",false));
    }
    static void resume(Context c,String reason){
        if(Bridge.running || !allowed(c))return;
        schedule(c);
        if(c.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED){
            Vault.record(c,"복구 보류 · 주변 기기 권한 필요");return;
        }
        try{
            c.startForegroundService(new Intent(c,Bridge.class).setAction("restore"));
            Vault.record(c,reason);
        }catch(RuntimeException e){Vault.record(c,"시스템이 자동 시작을 제한함 · 앱에서 연결 필요");}
    }
    public boolean onStartJob(JobParameters params){resume(this,"정기 점검 · 복구 요청");return false;}
    public boolean onStopJob(JobParameters params){return false;}
    public static class Boot extends BroadcastReceiver {
        public void onReceive(Context c,Intent i){
            String action=i.getAction();
            SharedPreferences p=Vault.prefs(c);
            if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)){
                Vault.record(c,"업데이트 완료 · 설정 유지");
                resume(c,"업데이트 후 재연결");return;
            }
            if(!Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)&&!Intent.ACTION_BOOT_COMPLETED.equals(action))return;
            if(!p.getBoolean("boot",false)||!p.getBoolean("wanted",false))return;
            String stage=Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(action)?"잠금 해제 전":"잠금 해제 후";
            Vault.record(c,"부팅 신호 · "+stage);
            resume(c,"재부팅 · "+stage+" 복구 요청");
        }
    }
}
