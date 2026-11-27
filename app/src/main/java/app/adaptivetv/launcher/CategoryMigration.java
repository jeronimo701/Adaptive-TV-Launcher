package app.adaptivetv.launcher;
import org.json.*;
/** Retire only the old built-in apps/system rows, preserving custom categories and installed apps. */
final class CategoryMigration {
    static boolean retired(String id){return id.equals("apps")||id.equals("system");}
    static void normalize(JSONObject values)throws JSONException{
        JSONArray source=new JSONArray(values.getString("categories")),kept=new JSONArray();boolean changed=false;
        for(int i=0;i<source.length();i++){JSONObject category=source.getJSONObject(i);if(retired(category.getString("id")))changed=true;else kept.put(category);}
        if(changed&&kept.length()==0)for(Category category:Category.defaults())kept.put(new JSONObject().put("id",category.id).put("title",category.title));if(changed)values.put("categories",kept.toString());
        java.util.List<String> keys=new java.util.ArrayList<>();for(java.util.Iterator<String> it=values.keys();it.hasNext();)keys.add(it.next());
        for(String key:keys){if(key.startsWith("category:")&&retired(values.optString(key)))values.put(key,"inbox");for(String prefix:new String[]{"pin:","scenario:","categoryIcon:"})if(key.startsWith(prefix)&&retired(key.substring(prefix.length())))values.remove(key);}
        if(kept.length()>0&&retired(values.optString("startCategory")))values.put("startCategory",kept.getJSONObject(0).getString("id"));
    }
    private CategoryMigration(){}
}
