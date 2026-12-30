package com.jmacailao.towersim;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

public class TowerActivity extends Activity {
    private Site site;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        site = new Site(this);
        setContentView(site);
    }

    @Override protected void onPause() {
        site.pauseGame();
        super.onPause();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) {
            getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION |
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
            site.invalidate();
        }
    }

    static class Site extends View {
        static final int INK = 0x211e41, WHITE = 0xfff4d6, GOLD = 0xffc342;
        static final int ORANGE = 0xe66a32, MINT = 0x66efd2;
        static final int WIDTH = 180, FLOOR = 22;
        final Paint paint = new Paint();
        final SharedPreferences save;
        final int[] centers = new int[13];
        Bitmap frame;
        Canvas canvas;
        int height, ground, roof, level, count, perfect, dropX;
        float time, fall, cooldown;
        long last;
        boolean paused, dropping;
        String feedback = "";

        Site(Context context) {
            super(context);
            paint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
            paint.setTextAlign(Paint.Align.CENTER);
            save = context.getSharedPreferences("tower", MODE_PRIVATE);
            level = save.getInt("level", 1);
            count = save.getInt("count", 0);
            perfect = save.getInt("perfect", 0);
            centers[0] = 90;
            for (int i = 1; i <= count; i++) centers[i] = save.getInt("floor" + i, 90);
            setFocusable(true);
            setOnClickListener(view -> primaryAction());
            setOnLongClickListener(view -> pauseGame());
            describeControls();
        }

        void describeControls() {
            String action = paused ? "Resume" : finished() ? "Next level" : "Drop floor";
            setLongClickable(!paused && !finished());
            setContentDescription("Level " + level + ", " + count + " of " + goal()
                + " floors. " + action + (isLongClickable() ? ". Long press to pause" : ""));
        }

        boolean pauseGame() {
            if (finished() || paused) return false;
            paused = true;
            describeControls();
            invalidate();
            return true;
        }

        int goal() { return Math.min(12, level + 4); }
        boolean finished() { return count == goal(); }

        void checkpoint() {
            save.edit().putInt("level", level).putInt("count", count)
                .putInt("perfect", perfect).putInt("floor" + count, centers[count]).apply();
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            height = Math.max(280, Math.round((float) WIDTH * h / w));
            frame = Bitmap.createBitmap(WIDTH, height, Bitmap.Config.ARGB_8888);
            canvas = new Canvas(frame);
        }

        int craneX() {
            return 90 + (int)(49 * Math.sin(time * Math.min(3.2, 1.15 + level * .16)));
        }

        @Override public boolean onTouchEvent(MotionEvent event) {
            if (event.getAction() != MotionEvent.ACTION_DOWN) return true;
            float y = event.getY() * height / getHeight();
            if (paused || finished()) {
                if (y >= height - 48) performClick();
            } else if (y < 44 && event.getX() > getWidth() * .79) {
                pauseGame();
            } else {
                performClick();
            }
            return true;
        }

        void primaryAction() {
            if (paused) {
                paused = false;
            } else if (finished()) {
                level++;
                count = perfect = 0;
                cooldown = time = 0;
                checkpoint();
            } else if (!dropping && cooldown <= 0) {
                dropX = craneX();
                fall = 0;
                dropping = true;
            }
            describeControls();
            invalidate();
        }

        void update(float dt) {
            time += dt;
            cooldown -= dt;
            if (!dropping) return;
            fall += dt;
            if (96 + fall * fall * 880 < roof - FLOOR) return;
            dropping = false;
            fall = 0;
            cooldown = .68f;
            int offset = Math.abs(dropX - centers[count]);
            if (offset > 21) {
                feedback = "MISSED! TRY AGAIN";
                return;
            }
            if (offset <= 5) {
                dropX = centers[count];
                perfect++;
                feedback = "PERFECT!";
            } else {
                feedback = "FLOOR BUILT!";
            }
            centers[++count] = dropX;
            checkpoint();
            describeControls();
        }

        void box(int x, int y, int w, int h, int color) {
            paint.setColor(0xff000000 | color);
            canvas.drawRect(x, y, x+w, y+h, paint);
        }

        void line(int x, int y, int endX, int endY, int color) {
            paint.setColor(0xff000000 | color);
            canvas.drawLine(x, y, endX, endY, paint);
        }

        void label(String text, int x, int y, int size, int color) {
            paint.setColor(0xff000000 | color);
            paint.setTextSize(size);
            canvas.drawText(text, x, y, paint);
        }

        void panel(int x, int y, int w, int h, int color) {
            box(x+2,y,w-4,h,INK);
            box(x,y+2,w,h-4,INK);
            box(x+2,y+2,w-4,h-4,color);
        }

        void sky() {
            int[] colors = {0x697acc,0x948cdc,0xd79bc8,0xffaa93,0xffcf8a,0xffde97};
            for (int i=0; i<colors.length-1; i++) {
                int band = height/5 + 1;
                for (int j=0; j<band; j+=4) {
                    int color = Color.rgb(
                        blend(colors[i], colors[i+1],16,j,band),
                        blend(colors[i], colors[i+1],8,j,band),
                        blend(colors[i], colors[i+1],0,j,band));
                    box(0,i*band+j,WIDTH,4,color);
                }
            }
            int sunY = height/2;
            for (int dy=-26; dy<=26; dy+=2) {
                int radius = (int)Math.sqrt(729-dy*dy);
                if (dy<8 || dy%6!=0) box(43-radius,sunY+dy,2*radius,2,0xfff1b0);
            }
            for (int i=0; i<7; i++) {
                int x = (int)(time * (2+i%3) + i*83)%240-45;
                int y = 67 + (i*41)%(height/2);
                box(x,y,40,3,0xffc2af);
                box(x+6,y-4,24,5,0xffd9bd);
                box(x+11,y-7,11,4,0xffd9bd);
                box(x-8,y+5,18,1,0xffddbc);
            }
            for (int layer=0; layer<3; layer++) {
                int color = new int[]{0xc3819e,0x785e92,0x403c70}[layer];
                for (int i=0; i<12; i++) {
                    int x = i*18-layer*6;
                    int y = height*55/100 + 31*layer + (i*37+layer*23)%49;
                    box(x,y,17,height,color);
                    box(x+4,y-5,9,5,color);
                    if (i%3==1) box(x+6,y-19,1,18,color);
                    for (int b=y+4; b<height-43; b+=7)
                        for (int a=x+2; a<x+16; a+=5)
                            if ((a*3+b)%7<3) box(a,b,2,3,layer==2?0xffb874:0xfba892);
                }
            }
        }

        int blend(int a, int b, int shift, int j, int total) {
            return (((a>>shift)&255)*(total-j) + ((b>>shift)&255)*j)/total;
        }

        void crane() {
            for (int y=42; y<height; y+=12) {
                box(153,y,14,12,0x9f4851);
                box(155,y,10,10,0xffb350);
                line(155,y,165,y+10,ORANGE);
                line(165,y,155,y+10,ORANGE);
            }
            line(24,47,158,22,INK);
            line(158,22,178,47,INK);
            box(156,22,5,25,GOLD);
            box(155,20,7,3,0xff534a);
            box(7,46,173,12,INK);
            box(8,47,172,10,GOLD);
            for (int x=9; x<180; x+=12) {
                line(x,48,x+6,56,ORANGE);
                line(x+6,56,x+12,48,ORANGE);
            }
            box(140,57,25,18,INK);
            box(142,58,21,15,GOLD);
            box(143,59,13,9,0x34618c);
            box(144,60,8,6,MINT);
            box(158,61,4,2,ORANGE);
            int x = dropping ? dropX : craneX();
            box(x-9,54,18,8,INK);
            box(x-7,56,14,4,ORANGE);
            int hook = dropping || cooldown>0 ? 72 : 81;
            box(x-3,62,1,hook-62,INK);
            box(x+2,62,1,hook-62,INK);
            box(x-4,hook-4,8,6,INK);
            box(x-3,hook-3,6,3,GOLD);
            if (cooldown>0) return;
            if (!dropping) {
                line(x,hook,x-28,96,INK);
                line(x,hook,x+28,96,INK);
                for (int y=122; y<roof-3; y+=7) box(x-1,y,2,3,WHITE);
            }
            floor(x,96+(int)(fall*fall*880),count+1);
        }

        void floor(int x, int y, int n) {
            box(x-36,y,72,22,INK);
            box(x-34,y+2,68,18,0x4877a4);
            box(x-34,y+2,68,2,WHITE);
            for (int i=-30; i<32; i+=16) {
                box(x+i,y+5,12,13,INK);
                box(x+i+1,y+6,10,10,(n+i)%3==0?GOLD:0x52c7d3);
                box(x+i+1,y+6,10,2,WHITE);
                box(x+i+5,y+6,1,10,INK);
                box(x+i+1,y+13,10,3,0x32759a);
            }
            box(x-35,y+18,70,2,0x94accc);
        }

        void worker(int x, int y, int shirt, int direction) {
            canvas.save();
            canvas.translate(x,y);
            canvas.scale(direction,1);
            int step = (int)(time*6)%2;
            box(-4,-3,3,3,INK);
            box(1,-3,3,3-step,INK);
            box(-4,-9,8,7,INK);
            box(-3,-8,6,4,shirt);
            box(-2,-8,1,4,WHITE);
            box(-4,-15,9,7,INK);
            box(-2,-13,6,4,0xffb078);
            box(2,-12,1,2,INK);
            box(-4,-17,8,4,GOLD);
            box(-2,-18,4,3,WHITE);
            box(-5,-14,11,2,ORANGE);
            int hand = cooldown>0 ? step*4 : 0;
            box(3,-7-hand,4,3,0xffbd86);
            box(6,-10-hand,1,7,INK);
            box(4,-11-hand,6,3,INK);
            box(5,-11-hand,4,1,WHITE);
            canvas.restore();
        }

        void site() {
            box(0,ground,180,90,INK);
            box(0,ground+2,180,4,0x9785a5);
            box(0,ground+9,180,3,0x554976);
            for (int i=0;i<180;i+=13) box(i,ground+16,7,2,GOLD);
            for (int i=1; i<=count; i++) floor(centers[i],ground-i*FLOOR,i);
            int top = ground-count*FLOOR;
            int target = centers[count];
            box(target-38,top,76,3,INK);
            for (int i=-36;i<36;i+=8) box(target+i,top,5,2,GOLD);
            if (!dropping) {
                int walk = (int)(5*Math.sin(time*3));
                worker(target-22+walk,top,ORANGE,1);
                worker(target+22-walk,top,MINT,-1);
            } else {
                worker(target-35,top+FLOOR,ORANGE,1);
                worker(target+35,top+FLOOR,MINT,-1);
            }
            if (cooldown>0 && !finished()) {
                panel(33,top-46,114,18,INK);
                label(feedback,90,top-33,10,feedback.startsWith("MISS")?GOLD:MINT);
                for (int i=-3;i<=3;i++) {
                    int y = top-20-(int)((.68-cooldown)*(24+i*4));
                    box(target+i*12,y,2,3,GOLD);
                }
            }
        }

        void hud() {
            panel(6,7,136,32,INK);
            label("LEVEL "+level,37,24,12,GOLD);
            label(count+"/"+goal()+" FLOORS",104,24,10,WHITE);
            for (int i=0;i<goal();i++) {
                int segment = 120/goal();
                box(14+i*segment,29,segment-2,4,i<count?MINT:0x534f79);
            }
            panel(148,7,26,27,INK);
            box(156,15,3,11,WHITE);
            box(163,15,3,11,WHITE);
            String action = dropping ? "BUILDING..." : "DROP FLOOR";
            if (paused || finished()) {
                canvas.drawColor(0x90211e41);
                int y = height/2-34;
                panel(16,y,148,68,0x38345d);
                label(paused?"PAUSED":"LEVEL "+level,90,y+21,15,GOLD);
                label(paused?"AIM FOR THE CENTER":"TOWER COMPLETE!",90,y+38,12,WHITE);
                label(perfect+" PERFECT DROPS",90,y+55,10,MINT);
                action = paused?"RESUME":"NEXT LEVEL";
            } else if (count==0 && !dropping && cooldown<=0) {
                panel(29,ground-56,122,21,INK);
                label("AIM FOR THE CENTER",90,ground-42,10,WHITE);
            }
            box(0,height-47,180,47,INK);
            int y = height-41;
            panel(9,y,162,37,ORANGE);
            box(11,y+2,158,28,GOLD);
            box(13,y+2,154,2,WHITE);
            label(action,90,y+22,15,INK);
            for (int x : new int[]{27,153}) {
                box(x-2,y+11,4,7,INK);
                for (int i=0;i<5;i++) box(x-5+i,y+17+i,11-2*i,1,INK);
            }
        }

        @Override protected void onDraw(Canvas screen) {
            long now = SystemClock.uptimeMillis();
            float dt = Math.min(.05f,(now-last)/1000f);
            last = now;
            // Scroll the tower once the roof approaches the crane.
            ground = height - 71 + Math.max(0, count * FLOOR - (height - 245));
            roof = ground - count * FLOOR;
            if (!paused && !finished()) update(dt);
            sky();
            crane();
            site();
            hud();
            screen.drawBitmap(frame,null,new Rect(0,0,getWidth(),getHeight()),null);
            if (!paused && !finished()) postInvalidateOnAnimation();
        }
    }
}
