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
        v.setBackground(new Drawable(){
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            void glow(Canvas c,float x,float y,float radius,int color){
                p.setShader(new RadialGradient(x,y,radius,color,color&0xffffff,Shader.TileMode.CLAMP));c.drawPaint(p);
            }
            public void draw(Canvas c){
                float x=getBounds().width(),y=getBounds().height();if(x*y==0)return;
                c.drawColor(0xff081132);
                glow(c,x*.12f,y*.02f,y*.69f,0xff0868d9);
                glow(c,x*1.08f,y*.32f,y*.5f,0xc45425ec);
                glow(c,x*.05f,y*.94f,y*.45f,0x883338bb);
            }
            public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}public int getOpacity(){return PixelFormat.OPAQUE;}
        });
        v.setOnApplyWindowInsetsListener((view,i)->{
            Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            view.setPadding(b.left,b.top,b.right,b.bottom);return i;});
    }
    static void style(Button b,int kind){
        Context c=b.getContext();b.setAllCaps(false);b.setStateListAnimator(null);b.setBackgroundTintList(null);
        b.setTextSize(15);b.setMinWidth(0);b.setMinimumWidth(0);b.setPadding(dp(c,4),0,dp(c,4),0);
        b.setTypeface(Typeface.create("sans-serif-medium",0));b.setTextColor(kind==1?0xff082663:kind==3?0xffffc6d3:Color.WHITE);
        GradientDrawable bg= switch(kind){
            case 1 -> shape(c,28,0xf5ffffff,0xfff8ffff,0xff9ff5ff,0xff77c6ff);
            case 2 -> shape(c,28,0x99e5ffff,0xff0385e1,0xff2146cf,0xff5337dc);
            default -> shape(c,28,0x50d5efff,0x25ffffff,0x10accaff);
        };
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x55ffffff),bg,null));
    }
    static LinearLayout card(LinearLayout parent,boolean hero){
        Context c=parent.getContext();LinearLayout panel=new LinearLayout(c);panel.setOrientation(LinearLayout.VERTICAL);
        boolean compact=c.getResources().getConfiguration().screenHeightDp<735;int pad=dp(c,compact?12:17);panel.setPadding(pad,dp(c,compact?7:14),pad,dp(c,compact?9:16));
        panel.setBackground(hero?shape(c,28,0x99befaff,0xdd168ef2,0xcc115ee9,0xc43724ce):shape(c,26,0x50bcdfff,0x32d3f7ff,0x16aacaff));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(c,compact?9:15);parent.addView(panel,lp);return panel;
    }
    static class Bulb extends View {
        final Paint p=new Paint(3);
        Bulb(Context c){super(c);}
        protected void onDraw(Canvas c){
            c.scale(getWidth()/64f,getHeight()/64f);
            p.setStyle(Paint.Style.FILL);
            p.setShader(new RadialGradient(32,32,32,0x994efaff,0x004efaff,Shader.TileMode.CLAMP));c.drawCircle(32,32,32,p);
            p.setShader(null);p.setColor(0xffffffff);p.setStrokeCap(Paint.Cap.ROUND);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.6f);
            Path path=new Path();path.moveTo(26,41);path.cubicTo(26,36,19,35,19,27);path.cubicTo(19,10,45,10,45,27);path.cubicTo(45,35,38,36,38,41);path.close();c.drawPath(path,p);
            c.drawLine(27,46,37,46,p);c.drawLine(30,51,34,51,p);
            c.drawLine(32,40,32,31,p);c.drawLine(32,31,28,27,p);c.drawLine(32,31,36,27,p);
            for(int a=-90;a<=90;a+=45){c.save();c.rotate(a,32,27);c.drawLine(32,6,32,9,p);c.restore();}
        }
    }
}
