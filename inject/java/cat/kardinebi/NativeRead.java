package cat.kardinebi;
/** Small verified model accessors; cache misses, avoid repeated method scans. */
final class NativeRead {
 private static final java.util.Map<String,java.lang.reflect.Method> methods=new java.util.HashMap<>();
 private static final java.util.Set<String> absent=new java.util.HashSet<>();
 static Object get(Object object,String name){
  if(object==null)return null;
  String key=object.getClass().getName()+"#"+name;
  try{
   java.lang.reflect.Method m;
   synchronized(methods){if(absent.contains(key))return null;m=methods.get(key);if(m==null){try{m=object.getClass().getMethod(name);m.setAccessible(true);if(methods.size()<256)methods.put(key,m);}catch(NoSuchMethodException e){if(absent.size()<256)absent.add(key);return null;}}}
   return m.invoke(object);
  }catch(Throwable error){return null;}
 }
 static Object field(Object object,String name){try{return object.getClass().getField(name).get(object);}catch(Throwable ignored){return null;}}
 static long number(Object object){return object instanceof Number?((Number)object).longValue():0;}
 static String string(Object object){return object instanceof String?(String)object:"";}
 static String uid(Object user){return string(get(user,"getUid"));}
 static String aid(Object post){return string(get(post,"getAid"));}
 /**
  * The VideoItemParams an assem is currently showing.
  *
  * Every TikTok release renames the field that holds it -- 47.2.41 called the
  * cell proxy LLJJJJLIIL, 47.4.42 calls it cellProxy -- so the name is not
  * written down here at all. What is stable is the shape: ReusedAssem keeps
  * one LX/11ai (the proxy) and that proxy holds the payload in LL. The proxy
  * field is found by its type, and only once per class.
  */
 static Object item(Object component){
  if(component==null)return null;
  Object payload=field(field(component,"cellProxy"),"LL");
  if(payload==null)payload=field(field(component,"LLJJJJLIIL"),"LL");
  if(payload!=null)return payload;
  // Neither of the two names this mod has seen so far. The proxy's *type* is
  // the stable half: a ReusedAssem keeps exactly one field of it, and the
  // payload is behind LL on it. The class is asked once, then remembered.
  for(java.lang.reflect.Field field:fields(component.getClass())){
   try{
    if(!field.getType().getName().equals(PROXY))continue;
    field.setAccessible(true);
    Object inner=field(field.get(component),"LL");
    if(inner!=null)return inner;
   }catch(Throwable ignored){}
  }
  return null;
 }

 /** The cell proxy of ReusedAssem, whose name TikTok keeps and whose field does not. */
 private static final String PROXY="X.11ai";

 private static final java.util.Map<Class<?>,java.lang.reflect.Field[]> FIELDS=new java.util.HashMap<>();

 private static java.lang.reflect.Field[] fields(Class<?> type){
  synchronized(FIELDS){
   java.lang.reflect.Field[] known=FIELDS.get(type);
   if(known!=null)return known;
   java.util.List<java.lang.reflect.Field> out=new java.util.ArrayList<>();
   for(Class<?> at=type;at!=null;at=at.getSuperclass()){
    for(java.lang.reflect.Field field:at.getDeclaredFields())out.add(field);
   }
   known=out.toArray(new java.lang.reflect.Field[0]);
   if(FIELDS.size()<128)FIELDS.put(type,known);
   return known;
  }
 }
 static void floating(Object object,String name,float value)throws Exception{
  java.lang.reflect.Method method=object.getClass().getMethod(name,float.class);method.setAccessible(true);method.invoke(object,value);
 }
}
