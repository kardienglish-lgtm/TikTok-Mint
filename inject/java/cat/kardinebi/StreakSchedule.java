package cat.kardinebi;
import java.util.Calendar;import android.content.Context;
/** A local account schedule. Sending always still requires a fresh waiting streak. */
final class StreakSchedule {
 static final String KEY="streak_send_minute";
 /** First-run default; the user can change it or explicitly choose no schedule. */
 static final int DEFAULT_MINUTE=20*60+30;
 static int minute(){try{int v=AccountAppearance.prefs(Kardinebi.context()).getInt(KEY,-1);return v>=0&&v<1440?v:-1;}catch(Throwable ignored){return -1;}}
 static boolean ensureDefault(){
  try {
   android.content.SharedPreferences p=AccountAppearance.prefs(Kardinebi.context());
   if(p==null||p.contains(KEY))return false;
   p.edit().putInt(KEY,DEFAULT_MINUTE).apply();
   return true;
  } catch(Throwable ignored){return false;}
 }
 static boolean due(long now,int minute){if(minute<0)return true;Calendar c=Calendar.getInstance();c.setTimeInMillis(now);return c.get(Calendar.HOUR_OF_DAY)*60+c.get(Calendar.MINUTE)>=minute;}
 static long delay(long now,long cadence){int minute=minute();if(minute<0)return cadence;Calendar c=Calendar.getInstance();c.setTimeInMillis(now);c.set(Calendar.HOUR_OF_DAY,minute/60);c.set(Calendar.MINUTE,minute%60);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);long until=c.getTimeInMillis()-now;return until>0?Math.max(1000,Math.min(cadence,until)):cadence;}
 /** The next moment worth waking for: today's time if still ahead, a short retry while sends are pending, else tomorrow's time. */
 static long next(long now,int minute,boolean retry,long cadence){if(minute<0)return now+cadence;Calendar c=Calendar.getInstance();c.setTimeInMillis(now);c.set(Calendar.HOUR_OF_DAY,minute/60);c.set(Calendar.MINUTE,minute%60);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);long today=c.getTimeInMillis();if(now<today)return today;if(retry&&now<today+3*60*60*1000L)return now+5*60*1000L;c.add(Calendar.DAY_OF_YEAR,1);return c.getTimeInMillis();}
 static boolean sameDay(long a,long b){if(b<=0)return false;Calendar x=Calendar.getInstance(),y=Calendar.getInstance();x.setTimeInMillis(a);y.setTimeInMillis(b);return x.get(Calendar.ERA)==y.get(Calendar.ERA)&&x.get(Calendar.YEAR)==y.get(Calendar.YEAR)&&x.get(Calendar.DAY_OF_YEAR)==y.get(Calendar.DAY_OF_YEAR);}
 static int parse(String value){if(value==null||!value.matches("[0-9]{1,2}:[0-9]{2}"))return -2;String[] p=value.split(":");int h=Integer.parseInt(p[0]),m=Integer.parseInt(p[1]);return h<24&&m<60?h*60+m:-2;}
 static String label(){int m=minute();return m<0?Local.of("Когда серия ждёт продления"):Local.of("В ")+clock(m);}
 /** The chosen minute as the device shows a clock: its locale and its 12- or 24-hour setting. */
 static String clock(int minute){
   // Always 24-hour, in the device local time zone: no AM or PM anywhere.
   return String.format(java.util.Locale.ROOT,"%02d:%02d",minute/60,minute%60);
  }
 static void choose(final Context c,final Runnable changed){
  final Skin skin=Skin.material3(c);
  Panel p=Panel.with(c,skin,Local.of("Время автопродления"));
  p.text(Local.of("В выбранное время устройства — одна отправка в день друзьям с действующим огоньком. Для точного запуска в фоне разрешите будильники и работу без ограничений батареи."));
  final int[] value={minute()<0?1200:minute()};
  final android.widget.TextView hourText=new android.widget.TextView(c);
  final android.widget.TextView minuteText=new android.widget.TextView(c);
  final Runnable show=()->{
    hourText.setText(String.format(java.util.Locale.ROOT,"%02d",value[0]/60));
    minuteText.setText(String.format(java.util.Locale.ROOT,"%02d",value[0]%60));
  };
  show.run();
  android.widget.LinearLayout row=new android.widget.LinearLayout(c);
  row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
  row.setGravity(android.view.Gravity.CENTER);
  row.addView(unit(c,skin,hourText,true,value,show));
  android.widget.TextView colon=new android.widget.TextView(c);
  colon.setText(":");
  colon.setTextSize(36);
  colon.setTextColor(skin.text);
  colon.setPadding(dp(c,8),0,dp(c,8),0);
  row.addView(colon);
  row.addView(unit(c,skin,minuteText,false,value,show));
  p.view(row);
  p.primaryKeepOpen(Local.of("Сохранить"),()->{set(value[0]);Streaks.setEnabled(true);StreakAlarm.permissions(c);p.close();if(changed!=null)changed.run();});
  p.quiet(Local.of("Без расписания"),()->{set(-1);if(changed!=null)changed.run();});
  p.show();
}
 static android.widget.LinearLayout unit(Context c,Skin skin,final android.widget.TextView number,final boolean hours,final int[] value,final Runnable show){
  android.widget.LinearLayout box=new android.widget.LinearLayout(c);
  box.setOrientation(android.widget.LinearLayout.VERTICAL);
  box.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
  box.addView(pill(c,skin,true,()->{shift(value,hours,1);show.run();}),new android.widget.LinearLayout.LayoutParams(dp(c,72),dp(c,40)));
  number.setTextSize(40);
  number.setTextColor(skin.text);
  number.setGravity(android.view.Gravity.CENTER);
  android.graphics.drawable.GradientDrawable tile=new android.graphics.drawable.GradientDrawable();
  tile.setColor(skin.card);
  tile.setCornerRadius(dp(c,20));
  number.setBackground(tile);
  box.addView(number,new android.widget.LinearLayout.LayoutParams(dp(c,72),dp(c,80)));
  box.addView(pill(c,skin,false,()->{shift(value,hours,-1);show.run();}),new android.widget.LinearLayout.LayoutParams(dp(c,72),dp(c,40)));
  return box;
 }
 static android.widget.ImageView pill(Context c,Skin skin,boolean up,final Runnable action){
  // the stepper arrows: the same chevron turned, not text triangles
  android.widget.ImageView t=new android.widget.ImageView(c);
  t.setImageDrawable(SettingsGlyph.make("expand_more",skin.text));
  t.setRotation(up?180f:0f);
  t.setScaleType(android.widget.ImageView.ScaleType.CENTER);
  android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable();
  shape.setColor(skin.card);
  shape.setCornerRadius(dp(c,20));
  t.setBackground(shape);
  t.setOnClickListener(v->action.run());
  return t;
 }
 /** One step: an hour is 60 minutes of the day, a minute is one minute; both wrap around. */
 static void shift(int[] value,boolean hours,int dir){
  int h=value[0]/60, m=value[0]%60;
  if(hours) h=((h+dir)%24+24)%24;
  else m=((m+dir)%60+60)%60;
  value[0]=h*60+m;
 }
 static int dp(Context c,int v){return Math.round(v*c.getResources().getDisplayMetrics().density);}
 static void set(int minute){AccountAppearance.prefs(Kardinebi.context()).edit().putInt(KEY,minute).apply();android.content.Context c=Kardinebi.context();if(c!=null){StreakAlarm.schedule(c,false);Streaks.round(c);}}
}
