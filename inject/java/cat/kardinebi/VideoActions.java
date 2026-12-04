package cat.kardinebi;
import android.content.Context;import android.view.View;import java.lang.ref.WeakReference;
/** Extra actions on a long press of the native Share slot. Native tap stays intact. */
public final class VideoActions {
 private static volatile Object selected;
 private static volatile WeakReference<View> selectedView=new WeakReference<View>(null);
 static void accountChanged(){selected=null;selectedView=new WeakReference<View>(null);}
 static void selected(Object holder,Object post){
  Object content=NativeRead.get(holder,"getContentView");
  if(content instanceof View){selected=post;selectedView=new WeakReference<View>((View)content);Repost.reload();}
 }
 public static String currentId(){Object post=downloadPost();return post==null?null:NativeRead.aid(post);}
 public static long currentPublishedTime(){Object post=downloadPost();return post==null?0:NativeRead.number(NativeRead.get(post,"getCreateTime"));}
 public static void captureShare(Object component){try{Object content=NativeRead.get(component,"getContentView"),post=NativeRead.get(NativeRead.item(component),"getAweme");if(content instanceof View&&post!=null){selected=post;selectedView=new WeakReference<View>((View)content);}}catch(Throwable error){Diary.note("share: "+error);}}
 static Object downloadPost(){View row=selectedView.get();return row!=null&&row.isShown()&&row.isAttachedToWindow()?selected:null;}
 /**
  * The post a dialog's "save" is about, or nothing when the dialog belongs to another screen.
  *
  * A photo in a comment opens on a screen of its own, with the video still alive underneath it, and that
  * screen's menu has a "save photo" too. Taking that one over offered the video behind instead of the photo.
  */
 static Object downloadPost(Context from){
  Object post=downloadPost();if(post==null)return null;
  View row=selectedView.get();android.app.Activity asked=activity(from),shown=row==null?null:activity(row.getContext());
  return asked!=null&&shown!=null&&asked!=shown?null:post;
 }
 private static android.app.Activity activity(Context context){
  for(int i=0;i<12&&context!=null;i++){
   if(context instanceof android.app.Activity)return (android.app.Activity)context;
   if(!(context instanceof android.content.ContextWrapper))return null;
   context=((android.content.ContextWrapper)context).getBaseContext();
  }
  return null;
 }
 public static void bindNative(Object component){
  Object content=NativeRead.get(component,"getContentView");
  if(content instanceof View){View root=(View)content;View.OnLongClickListener hold=v->{Object post=NativeRead.get(NativeRead.item(component),"getAweme");show(v,post);return true;};
   root.setOnLongClickListener(hold);
   for(int id:new int[]{0x7f0a76eb,0x7f0a76d4,0x7f0a5f35}){View target=root.findViewById(id);if(target!=null)target.setOnLongClickListener(hold);}
  }
 }
 private static void show(View anchor,final Object post){
  View row=selectedView.get();
  if(post==null || NativeRead.aid(post).length()==0){Screen.say(Text.VIDEO_NOT_READY);return;}
  final View selectedRow=row!=null&&row.isShown()&&row.getRootView()==anchor.getRootView()&&NativeRead.aid(post).equals(NativeRead.aid(selected))?row:anchor;
  Context c=anchor.getContext();Panel panel=Panel.with(c,Skin.material3(c),Text.VIDEO_ACTIONS);
   panel.item("download",Text.ACT_DOWNLOAD,Text.ACT_DOWNLOAD_HINT,()->chooseDownload(c,post));
 panel.item("play_circle",Text.ACT_PLAYBACK,Text.ACT_PLAYBACK_HINT,()->playback(c));
  panel.item("image",Text.SAVE_FRAME,Text.ACT_FRAME_HINT,()->FrameCapture.capture(selectedRow,NativeRead.aid(post)));
  panel.item("visibility_off",Text.ACT_HIDE,Text.ACT_HIDE_HINT,()->{
   Panel more=Panel.with(c,Skin.material3(c),Text.ACT_HIDE);
   if(NativeRead.number(NativeRead.get(post,"getRecommendCardType"))>0)more.item("block",Text.BLOCK_SUGGESTION,null,()->FeedBlacklist.addCard(post));
   more.danger("block",Text.BLOCK_AUTHOR,null,()->FeedBlacklist.addPost(post));more.quiet(Text.CLOSE,null).show();
  });
  panel.quiet(Text.CLOSE,null);panel.show();
 }
 static void playback(Context c){Panel panel=Panel.with(c,Skin.material3(c),Text.ACT_PLAYBACK);
  panel.item("speed",Text.PLAYER_SPEED,null,()->PlayerTools.choose(c));
  panel.item("fast_rewind",Text.SEEK_BACK,PlayerTools.step()+Local.of(" с"),null,()->PlayerTools.seek(false,false));
  panel.item("fast_forward",Text.SEEK_FORWARD,PlayerTools.step()+Local.of(" с"),null,()->PlayerTools.seek(true,false));
  panel.item("timeline",Text.SEEK_SMOOTH,null,null,()->PlayerTools.seek(false,true));panel.quiet(Text.CLOSE,null).show();
 }
 static void chooseDownload(Context c,Object post){save(post,0);}
 static void save(Object post,boolean forceAudio){
  save(post,forceAudio?3:0);
 }
 static void save(Object post,int mode){
  // The default save button follows the format picked in settings.
  if(mode==0){int chosen=Download.mode();if(chosen==2)mode=3;else if(chosen==3)mode=4;}
  Object video=NativeRead.get(post,"getVideo");boolean audio=mode==3,mute=mode==4;
  if(post==null||(!audio&&video==null)){Screen.say(Text.VIDEO_NOT_READY);return;}
  java.util.List<String> urls=new java.util.ArrayList<>();
  if(audio){String one=DownloadQuality.audio(post,video);Diary.note("audio: "+(one!=null?"found":"no source on this post"));if(one!=null)urls.add(one);}
  else{
   Object base=null;String picked="getDownloadNoWatermarkAddr";
   if(Download.isEnabled()){
    // getDownloadNoWatermarkAddr is empty on some posts; a couple of TikTok's other
    // getters carry the same no-watermark file under a different name there
    // the play address first: it is the file TikTok plays without the logo. The
    // no-watermark getter is only a fallback, since on some posts it hands back a
    // file that already carries the logo, and the journal shows which one was taken.
    for(String name:new String[]{"getPlayAddr","getDownloadNoWatermarkAddr","getNoWatermarkAddr","getPlayAddrNoWatermark"}){
     base=NativeRead.get(video,name);
     if(DownloadQuality.first(base)!=null){picked=name;break;}
     base=null;
    }
   } else {
    base=NativeRead.get(video,"getDownloadAddr");picked="getDownloadAddr";
   }
   if(DownloadQuality.first(base)==null){base=NativeRead.get(video,"getPlayAddr");picked="getPlayAddr";}
   Diary.note("save: address source="+picked);
   urls=DownloadQuality.all(DownloadQuality.video(video,base,mute?0:mode));
  }
  // one line per save, so a failed one can be read from the journal
  Diary.note("save: mode="+mode+" audio="+audio+" mute="+mute+" noWatermark="+Download.isEnabled()+" urls="+urls.size());
  if(urls.isEmpty()){Diary.note("save: nothing to fetch (mode "+mode+")");Screen.say(audio?Text.AUDIO_NOT_AVAILABLE:Text.VIDEO_NOT_READY);return;}
  Context context=Kardinebi.context();if(context!=null)transfer(context.getApplicationContext(),urls,audio?1:mute?4:0,NativeRead.aid(post));
 }

 private static void savePhoto(Object post,DownloadQuality.Choice choice){
  if(post==null||choice==null||choice.candidates().isEmpty()){Screen.say(Text.PHOTO_NOT_AVAILABLE);return;}
  Context context=Kardinebi.context();if(context!=null)transfer(context.getApplicationContext(),choice.candidates(),2,NativeRead.aid(post));
 }
 private static void saveAddress(Object post,DownloadQuality.Choice choice){
  if(post==null||choice==null||choice.candidates().isEmpty()){Screen.say(Text.VIDEO_NOT_READY);return;}
  Context context=Kardinebi.context();if(context!=null)transfer(context.getApplicationContext(),choice.candidates(),0,NativeRead.aid(post));
 }
 /** One file from the first address that works; null when cancelled. Throws the last error otherwise. */
 private static String fetchOne(Context c,String key,java.util.List<String> addresses,int kind,String aid,java.io.File temporary,DownloadTasks.Control control,int index,int total,String suffix)throws Exception{
  final boolean audio=kind==1,image=kind==2,mute=kind==4;final int slot=index,count=Math.max(1,total);
  Throwable last=null;
  for(String address:addresses){
   if(control.cancelled())return null;
   try{
    temporary.delete();
    if(!Net.download(address,temporary,(percent,got,size)->{int overall=(slot*100+percent)/count;DownloadTasks.progress(key,overall);Screen.progress(key,Text.DOWNLOADING,overall);},control)){last=new java.io.IOException("Download failed or cancelled");continue;}
    if(mute){java.io.File silent=new java.io.File(temporary.getParentFile(),temporary.getName()+".silent.mp4");boolean stripped=VideoOnly.stripAudio(temporary,silent);Diary.note("mute: strip "+(stripped?"ok":"failed")+" size="+temporary.length());if(stripped)temporary=silent;}
    String[] format=audio?DownloadQuality.audioFormat(temporary):image?DownloadQuality.imageFormat(temporary):DownloadQuality.videoFormat(temporary);
    String base=aid==null||aid.length()==0?"post":aid.replaceAll("[^A-Za-z0-9_-]","_");
    return MediaFiles.save(c,temporary,"kardinebi_"+base+suffix+"_"+java.util.UUID.randomUUID()+"."+format[0],format[1],control);
   }catch(Throwable error){last=error;Diary.note("media source failed: "+error);}
  }
  if(last instanceof Exception)throw (Exception)last;
  throw new java.io.IOException(String.valueOf(last));
 }
 private static void saveAllPhotos(Object post,java.util.List<DownloadQuality.Choice> photos){
  if(post==null||photos==null||photos.isEmpty()){Screen.say(Text.PHOTO_NOT_AVAILABLE);return;}
  Context context=Kardinebi.context();if(context==null)return;
  final Context c=context.getApplicationContext();final String aid=NativeRead.aid(post);
  final java.util.List<DownloadQuality.Choice> list=new java.util.ArrayList<>(photos);
  final String key="media_"+java.util.UUID.randomUUID();
  final DownloadTasks.Control control=DownloadTasks.begin(key,Text.allPhotos(list.size()),"kardinebi",()->saveAllPhotos(post,list));
  control.limit=320L*1024L*1024L;Screen.progress(key,Text.DOWNLOADING,0);
  boolean queued=MediaQueue.add(()->{
   int saved=0;String where=null;java.io.File temporary=new java.io.File(c.getCacheDir(),key+".media");
   try{
    for(int i=0;i<list.size()&&!control.cancelled();i++){
     try{String done=fetchOne(c,key,list.get(i).candidates(),2,aid,temporary,control,i,list.size(),"_"+(i+1));if(done!=null){saved++;where=done;}}
     catch(Throwable error){Diary.note("photo "+(i+1)+": "+error);}
     finally{temporary.delete();}
    }
   }finally{
    boolean success=saved>0;
    DownloadTasks.finish(key,success);
    if(success){if(saved<list.size()&&!control.cancelled())Screen.say(Text.photosSaved(saved,list.size()));Screen.progressDone(key,where);}
    else{Screen.progressGone(key);if(!control.cancelled())Screen.say(Text.MEDIA_FAILED);}
   }
  });
  if(!queued){DownloadTasks.finish(key,false);Screen.progressGone(key);Screen.say(Text.MEDIA_FAILED);}
 }
 private static void transfer(Context c,java.util.List<String> addresses,int kind,String aid){
  final boolean audio=kind==1,image=kind==2;
  final String key="media_"+java.util.UUID.randomUUID();
  final DownloadTasks.Control control=DownloadTasks.begin(key,audio?Text.SAVE_AUDIO:image?Text.SAVE_IMAGE:Text.SAVE_VIDEO,"kardinebi",()->transfer(c,addresses,kind,aid));
  control.limit=320L*1024L*1024L;Screen.progress(key,Text.DOWNLOADING,0);
  boolean queued=MediaQueue.add(()->{
   boolean success=false;String savedTo=null;java.io.File temporary=new java.io.File(c.getCacheDir(),key+".media");
   try{
    savedTo=fetchOne(c,key,addresses,kind,aid,temporary,control,0,1,"");success=savedTo!=null;
    if(!success&&!control.cancelled())throw new java.io.IOException("Download failed or cancelled");
   }catch(Throwable error){Diary.note("media save: "+error);if(!control.cancelled())Screen.say(Text.MEDIA_FAILED);}
   finally{temporary.delete();DownloadTasks.finish(key,success);if(success)Screen.progressDone(key,savedTo);else Screen.progressGone(key);}
  });
  if(!queued){DownloadTasks.finish(key,false);Screen.progressGone(key);Screen.say(Text.MEDIA_FAILED);}
 }
}
