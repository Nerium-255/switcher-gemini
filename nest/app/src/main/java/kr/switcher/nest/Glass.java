package kr.switcher.nest;
import android.app.Activity;
import android.content.Context;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;

final class Glass {
    static int dp(Context c,int n){return Math.round(c.getResources().getDisplayMetrics().density*n);}
    static GradientDrawable shape(Context c,int radius,int stroke,int... colors){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,colors);
        g.setCornerRadius(dp(c,radius));g.setStroke(dp(c,1),stroke);return g;
    }
    static void setup(Activity a,View v){
        Window w=a.getWindow();w.setDecorFitsSystemWindows(false);
        v.post(()->{
            WindowInsetsController bars=v.getWindowInsetsController();
            if(bars!=null)bars.setSystemBarsAppearance(0,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        });
        v.setBackgroundColor(0xff0b1221);
        v.setOnApplyWindowInsetsListener((view,i)->{
            Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            view.setPadding(b.left,b.top,b.right,b.bottom);return i;});
    }
    static void style(Button b,int kind){
        Context c=b.getContext();b.setAllCaps(false);b.setStateListAnimator(null);b.setBackgroundTintList(null);
        b.setTextSize(15);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(c,4),0,dp(c,4),0);
        b.setTypeface(Typeface.create("sans-serif-medium",0));b.setTextColor(kind==3?0xffffaab7:kind==2?0xff83caff:0xfff0f5ff);
        GradientDrawable bg= switch(kind){
            case 1 -> shape(c,12,0xff428ffe,0xff2088ff,0xff165aea);
            case 2 -> shape(c,12,0xff398aff,0xff133568,0xff122b51);
            default -> shape(c,12,0xff354660,0xff192539,0xff151e31);
        };
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55ffffff),bg,null));
    }
    static LinearLayout card(LinearLayout parent,boolean hero){
        Context c=parent.getContext();LinearLayout panel=new LinearLayout(c);panel.setOrientation(LinearLayout.VERTICAL);
        boolean compact=c.getResources().getConfiguration().screenHeightDp<735;int pad=dp(c,compact?12:17);panel.setPadding(pad,dp(c,compact?7:14),pad,dp(c,compact?9:16));
        panel.setBackground(shape(c,16,0xff2b3950,0xff172134,0xff151e30));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(c,compact?9:15);parent.addView(panel,lp);return panel;
    }
}
