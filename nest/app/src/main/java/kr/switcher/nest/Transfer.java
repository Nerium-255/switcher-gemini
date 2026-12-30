package kr.switcher.nest;
import android.app.AlertDialog;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import android.view.WindowManager;
import android.text.InputType;
import java.io.*;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.*;
import org.json.JSONObject;
import static java.nio.charset.StandardCharsets.UTF_8;

final class Transfer {
    static void pick(Home h,boolean out){
        if(out && !h.saved.has("one")){h.toast("먼저 저장 후 연결을 누르세요.");return;}
        if(!out && (Bridge.running||h.test!=null)){h.toast("복원 전에 연결을 중지하세요.");return;}
        Intent i=new Intent(out?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType(out?"application/octet-stream":"*/*");
        if(out)i.putExtra(Intent.EXTRA_TITLE,"Switcher-Home.shb");
        try{h.startActivityForResult(i,out?41:42);}catch(Exception e){h.toast("파일 선택기를 열 수 없습니다.");}
    }
    static byte[] crypt(boolean out,byte[] input,char[] password)throws Exception{
        byte[] header=new byte[32];
        if(out){
            new SecureRandom().nextBytes(header);
            header[0]='S';header[1]='H';header[2]='B';header[3]=1;
        }else{
            if(input.length<48||input.length>16384||input[0]!='S'||input[1]!='H'||input[2]!='B'||input[3]!=1)throw new IOException();
            System.arraycopy(input,0,header,0,32);
        }
        PBEKeySpec spec=new PBEKeySpec(password,Arrays.copyOfRange(header,4,20),600000,256);
        byte[] k;
        try{k=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();}
        finally{spec.clearPassword();}
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        try{cipher.init(out?Cipher.ENCRYPT_MODE:Cipher.DECRYPT_MODE,new SecretKeySpec(k,"AES"),new GCMParameterSpec(128,header,20,12));}
        finally{Arrays.fill(k,(byte)0);}
        cipher.updateAAD(header);
        if(!out)return cipher.doFinal(input,32,input.length-32);
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        buf.write(header);buf.write(cipher.doFinal(input));return buf.toByteArray();
    }
    static void password(Home h,boolean out,Uri uri){
        EditText field=new EditText(h);
        field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        field.setSaveEnabled(false);field.setHint("비밀번호 10자 이상");
        AlertDialog a=new AlertDialog.Builder(h).setTitle(out?"설정 백업":"설정 복원")
            .setMessage(out?"마지막으로 저장한 설정을 백업합니다. 비밀번호를 잊으면 복원할 수 없습니다.":"저장된 설정을 교체합니다. 복원 후 설정을 확인하고 저장 후 연결을 누르세요.")
            .setView(field).setNegativeButton("취소",null).setPositiveButton(out?"백업":"복원",null).create();
        a.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);a.show();
        a.getButton(-1).setOnClickListener(v->{
            if(field.length()<10){field.setError("10자 이상 입력하세요.");return;}
            char[] pw=new char[field.length()];field.getText().getChars(0,pw.length,pw,0);field.setText("");a.dismiss();
            h.toast("처리 중입니다. 잠시 기다려 주세요.");
            new Thread(()->{
                try{
                    if(out){
                        JSONObject cfg=Vault.get(h);
                        if(!cfg.has("one"))throw new IOException();
                        cfg.put("boot",Vault.prefs(h).getBoolean("boot",false));
                        byte[] data=crypt(true,cfg.toString().getBytes(UTF_8),pw);
                        try(OutputStream stream=h.getContentResolver().openOutputStream(uri,"wt")){stream.write(data);}
                        h.runOnUiThread(()->h.toast("설정 백업 완료"));
                    }else{
                        ByteArrayOutputStream buf=new ByteArrayOutputStream();
                        try(InputStream stream=h.getContentResolver().openInputStream(uri)){
                            byte[] b=new byte[1024];int n;
                            while((n=stream.read(b))!=-1){if(buf.size()+n>16384)throw new IOException();buf.write(b,0,n);}
                        }
                        JSONObject cfg=new JSONObject(new String(crypt(false,buf.toByteArray(),pw),UTF_8));
                        for(String k:new String[]{"mac","key","secret","one"})if(cfg.getString(k).isEmpty())throw new IOException();
                        
                        h.runOnUiThread(()->{
                            if(h.isFinishing()||h.isDestroyed()||Bridge.running||h.test!=null)return;
                            try{
                                Recovery.stop(h,"설정 복원");
                                Vault.save(h,cfg,cfg.optBoolean("boot",false));
                                h.toast("복원 완료 · 저장 후 연결을 누르세요.");h.recreate();
                            }catch(Exception e){h.toast("복원 설정 저장 실패");}
                        });
                    }
                }catch(Exception e){h.runOnUiThread(()->h.toast(out?"백업 실패 · 저장 위치 확인":"복원 실패 · 비밀번호와 파일 확인"));}
                finally{Arrays.fill(pw,' ');}
            }).start();
        });
    }
}
