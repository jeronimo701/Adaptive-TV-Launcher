package app.adaptivetv.launcher;
final class GradientPresets {
    static final String[][] ALL={{"Мёд","#FF9800","#FFCF70"},{"Закат","#FF7043","#DB68CC"},{"Неон","#8C75FF","#43DAEF"},{"Океан","#36B9F1","#69E4BE"},{"Север","#67D8B2","#8897FF"},{"Графит","#444444","#CCCCCC"}};
    static org.json.JSONArray json(){org.json.JSONArray result=new org.json.JSONArray();for(String[] pair:ALL)result.put(new org.json.JSONArray(java.util.Arrays.asList(pair)));return result;}
    private GradientPresets(){}
}
