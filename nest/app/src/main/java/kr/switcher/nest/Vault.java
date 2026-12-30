package kr.switcher.nest;
import android.content.*;
import android.security.keystore.*;
import java.security.*;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;
import java.util.Base64;
import static java.nio.charset.StandardCharsets.UTF_8;
import org.json.JSONObject;

class Vault {
    static SharedPreferences prefs(Context c){return c.createDeviceProtectedStorageContext().getSharedPreferences("bridge",0);}
    private static SharedPreferences secrets(Context c){
        return c.getSharedPreferences("credentials",0);
    }
    static void clear(Context c){
        prefs(c).edit().clear().commit();secrets(c).edit().clear().commit();
    }
    static void record(Context c,String line){
        SharedPreferences p=prefs(c);
        String stamp=new java.text.SimpleDateFormat("MM/dd HH:mm:ss",java.util.Locale.KOREA).format(new java.util.Date());
        p.edit().putString("events",Retry.prepend(stamp+"  "+line,p.getString("events",""))).commit();
    }
    private static SecretKey key() throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if(store.containsAlias("home"))return (SecretKey)store.getKey("home",null);
        KeyGenerator kg=KeyGenerator.getInstance("AES","AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder("home",KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes("GCM").setEncryptionPaddings("NoPadding").build());
        return kg.generateKey();
    }
    static void save(Context c, JSONObject cfg,boolean boot) throws Exception {
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE,key());
        Base64.Encoder b=Base64.getEncoder();
        String data=b.encodeToString(cipher.doFinal(cfg.toString().getBytes(UTF_8)));
        String iv=b.encodeToString(cipher.getIV());
        if(!secrets(c).edit().putString("data",data).putString("iv",iv).commit())throw new java.io.IOException();
        SharedPreferences.Editor editor=prefs(c).edit().putBoolean("boot",boot);
        if(boot)editor.putString("data",data).putString("iv",iv);
        else editor.remove("data").remove("iv");
        if(!editor.commit())throw new java.io.IOException();
    }
    static JSONObject get(Context c) throws Exception {
        SharedPreferences p=c.getSystemService(android.os.UserManager.class).isUserUnlocked()?secrets(c):prefs(c);
        if(!p.contains("data")) return new JSONObject();
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
        Base64.Decoder b=Base64.getDecoder();
        cipher.init(Cipher.DECRYPT_MODE,key(),new GCMParameterSpec(128,b.decode(p.getString("iv",""))));
        return new JSONObject(new String(cipher.doFinal(b.decode(p.getString("data",""))),UTF_8));
    }
}
