package kr.switcher.nest;
import android.content.Context;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class UpgradeTest {
    private Context context(){return InstrumentationRegistry.getInstrumentation().getTargetContext();}
    @Test public void prepare()throws Exception{
        Context ctx=context();
        JSONObject fake=new JSONObject().put("key","demo-key").put("secret","demo-secret").put("one","demo-id").put("two","second-id").put("mainTwo",true).put("flip",true);
        Vault.save(ctx,fake,false);
        assertFalse(Vault.prefs(ctx).contains("data"));
        Vault.save(ctx,fake,true);
        assertTrue(Vault.prefs(ctx).getBoolean("boot",false));
        assertFalse(Vault.prefs(ctx).getString("data","").contains("demo-key"));
        assertEquals("demo-key",Vault.get(ctx).getString("key"));
        Vault.record(ctx,"upgrade-marker");
        assertTrue(Vault.prefs(ctx).getString("events","").contains("upgrade-marker"));
    }
    @Test public void verify()throws Exception{
        Context ctx=context();
        JSONObject cfg=Vault.get(ctx);
        assertEquals("demo-key",cfg.getString("key"));assertEquals("demo-secret",cfg.getString("secret"));
        assertEquals("demo-id",cfg.getString("one"));assertEquals("second-id",cfg.getString("two"));
        assertTrue(cfg.getBoolean("mainTwo"));assertTrue(cfg.getBoolean("flip"));
        assertTrue(Vault.prefs(ctx).getBoolean("boot",false));
        assertTrue(Vault.prefs(ctx).getString("events","").contains("upgrade-marker"));
        byte[] data=cfg.toString().getBytes("UTF-8");
        byte[] file=Transfer.crypt(true,data,"test-password".toCharArray());
        assertArrayEquals(data,Transfer.crypt(false,file,"test-password".toCharArray()));
        try{Transfer.crypt(false,file,"wrong-password".toCharArray());fail();}catch(java.security.GeneralSecurityException expected){}
        Vault.clear(ctx);
    }
}
