package app.adaptivetv.launcher;

/** Preview edits never write preferences until the user chooses Apply. */
final class ThemeDraft {
    final java.util.Map<String,Object> values=new java.util.HashMap<>();
    ThemeDraft(java.util.Map<String,?> original){for(String key:ThemePalette.KEYS)if(original.containsKey(key))values.put(key,original.get(key));for(String key:new String[]{"controlStyle","layout","background","backgroundDim","motion","searchVisible",VisualStyle.CARD_RADIUS_KEY})if(original.containsKey(key))values.put(key,original.get(key));for(String key:UiTuning.KEYS)if(original.containsKey("ui:"+key))values.put("ui:"+key,original.get("ui:"+key));}
    void preset(String id){if(!ThemePalette.validId(id))throw new IllegalArgumentException("Unknown theme");values.put("themeId",id);values.put("background","charcoal");for(String key:ThemePalette.COLOR_KEYS)values.remove(key);values.remove("iconBorderColor");values.remove("iconGradientColor");if(id.equals("eink")){values.put("iconEffect","solid");values.put("shadow",0);}}
    ThemePalette palette(){return new ThemePalette(values);}
    void validate()throws org.json.JSONException{ThemePalette.validateColors(new org.json.JSONObject(values));}
}
