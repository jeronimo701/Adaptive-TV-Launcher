package app.adaptivetv.launcher;

/** Original 48-unit vector artwork, shared by Android and the browser. No bitmap assets. */
final class CategoryIcons {
    static final String[][] ALL = {
        {"cinema","Кино","M 12 13 L 36 13 L 36 35 L 12 35 Z M 17 13 L 17 35 M 31 13 L 31 35|M 12 20 L 17 20 M 12 28 L 17 28 M 31 20 L 36 20 M 31 28 L 36 28"},
        {"tv","Телевидение","M 11 17 L 37 17 L 37 34 L 11 34 Z M 18 11 L 24 17 L 30 11|M 24 34 L 24 38 M 19 38 L 29 38"},
        {"players","Плеер","M 24 11 C 41 11 41 37 24 37 C 7 37 7 11 24 11 Z|M 21 18 L 30 24 L 21 30 Z"},
        {"youtube","Видео","M 15 15 L 33 15 Q 38 15 38 20 L 38 29 Q 38 34 33 34 L 15 34 Q 10 34 10 29 L 10 20 Q 10 15 15 15 Z|M 21 20 L 29 24 L 21 29 Z"},
        {"apps","Приложения","M 13 13 L 21 13 L 21 21 L 13 21 Z M 27 13 L 35 13 L 35 21 L 27 21 Z|M 13 27 L 21 27 L 21 35 L 13 35 Z M 27 27 L 35 27 L 35 35 L 27 35 Z"},
        {"system","Система","M 19 11 L 29 11 L 30 16 L 35 18 L 38 23 L 34 27 L 34 33 L 28 36 L 24 33 L 19 36 L 14 32 L 15 26 L 11 22 L 14 17 L 19 16 Z|M 24 19 C 31 19 31 29 24 29 C 17 29 17 19 24 19 Z"},
        {"home","Дом","M 10 23 L 24 11 L 38 23 M 15 20 L 15 36 L 33 36 L 33 20|M 21 36 L 21 26 L 27 26 L 27 36"},
        {"music","Музыка","M 20 31 L 20 15 L 35 12 L 35 28 M 20 20 L 35 17|M 20 31 C 20 38 10 38 10 33 C 10 29 16 28 20 31 Z M 35 28 C 35 35 25 35 25 30 C 25 26 31 25 35 28 Z"},
        {"radio","Радио","M 12 18 L 36 18 L 36 35 L 12 35 Z M 16 18 L 31 10|M 21 23 C 29 23 29 32 21 32 C 13 32 13 23 21 23 Z M 30 24 L 32 24 M 30 29 L 32 29"},
        {"games","Игры","M 16 18 L 32 18 Q 36 18 37 25 L 39 33 Q 39 38 34 35 L 29 30 L 19 30 L 14 35 Q 9 38 9 33 L 11 25 Q 12 18 16 18 Z|M 15 24 L 23 24 M 19 20 L 19 28 M 30 23 L 30 24 M 34 27 L 34 28"},
        {"stream","Трансляции","M 18 14 Q 9 24 18 34 M 13 10 Q 1 24 13 38 M 30 14 Q 39 24 30 34 M 35 10 Q 47 24 35 38|M 22 19 L 29 24 L 22 29 Z"},
        {"series","Сериалы","M 14 14 L 37 14 L 37 31 L 14 31 Z M 10 18 L 10 35 L 33 35|M 24 19 L 30 23 L 24 27 Z"},
        {"kids","Детям","M 15 18 C 6 16 12 7 18 15 M 30 15 C 36 7 42 16 33 18 M 24 14 C 41 14 41 37 24 37 C 7 37 7 14 24 14 Z|M 19 23 L 19 24 M 29 23 L 29 24 M 20 30 Q 24 34 28 30"},
        {"sport","Спорт","M 24 11 C 41 11 41 37 24 37 C 7 37 7 11 24 11 Z M 15 15 Q 24 24 33 33 M 33 15 Q 24 24 15 33|M 11 24 L 37 24 M 24 11 L 24 37"},
        {"news","Новости","M 11 13 L 33 13 L 33 35 Q 33 38 36 36 L 38 34 L 38 21 L 33 21 M 11 13 L 11 34 Q 11 37 15 37 L 35 37|M 16 18 L 27 18 M 16 23 L 27 23 M 16 28 L 20 28 L 20 32 L 16 32 Z M 24 28 L 28 28 M 24 32 L 28 32"},
        {"books","Книги","M 24 16 Q 17 11 10 14 L 10 35 Q 17 32 24 37 Q 31 32 38 35 L 38 14 Q 31 11 24 16 Z M 24 16 L 24 37|M 14 20 L 20 21 M 28 21 L 34 20"},
        {"education","Обучение","M 8 19 L 24 11 L 40 19 L 24 27 Z M 14 23 L 14 32 Q 24 38 34 32 L 34 23|M 40 19 L 40 32 M 38 33 L 42 33"},
        {"photos","Фото","M 11 13 L 37 13 L 37 35 L 11 35 Z M 11 32 L 20 23 L 26 29 L 30 25 L 37 32|M 29 18 C 33 18 33 22 29 22 C 25 22 25 18 29 18 Z"},
        {"camera","Камера","M 11 18 L 18 18 L 21 13 L 29 13 L 32 18 L 38 18 L 38 35 L 11 35 Z|M 24 21 C 33 21 33 32 24 32 C 15 32 15 21 24 21 Z"},
        {"files","Файлы","M 10 17 L 10 35 L 38 35 L 38 19 L 25 19 L 21 14 L 10 14 Z|M 15 25 L 32 25 M 15 30 L 27 30"},
        {"network","Сеть","M 24 17 L 24 26 M 14 31 L 14 26 L 34 26 L 34 31|M 19 10 L 29 10 L 29 17 L 19 17 Z M 9 31 L 19 31 L 19 38 L 9 38 Z M 29 31 L 39 31 L 39 38 L 29 38 Z"},
        {"downloads","Загрузки","M 12 29 L 12 37 L 36 37 L 36 29|M 24 10 L 24 29 M 17 22 L 24 29 L 31 22"},
        {"cloud","Облако","M 15 34 C 4 34 6 20 15 20 C 16 7 34 8 35 22 C 45 22 43 34 35 34 Z|M 24 32 L 24 21 M 19 26 L 24 21 L 29 26"},
        {"browser","Браузер","M 24 10 C 42 10 42 38 24 38 C 6 38 6 10 24 10 Z M 10 24 L 38 24|M 24 10 C 14 18 14 30 24 38 C 34 30 34 18 24 10 Z"},
        {"vpn","VPN","M 24 10 L 36 15 L 35 27 Q 33 34 24 39 Q 15 34 13 27 L 12 15 Z|M 18 24 L 22 28 L 30 20"},
        {"tools","Инструменты","M 31 11 L 26 17 L 31 22 L 37 17 Q 40 28 29 29 L 18 39 L 10 31 L 21 21 Q 18 11 31 11 Z|M 14 31 L 18 35"},
        {"shopping","Покупки","M 12 19 L 36 19 L 38 37 L 10 37 Z|M 18 20 L 18 15 C 18 7 30 7 30 15 L 30 20"},
        {"favorites","Избранное","M 24 10 L 28 19 L 38 20 L 31 27 L 33 37 L 24 32 L 15 37 L 17 27 L 10 20 L 20 19 Z"},
        {"clock","Время","M 24 11 C 41 11 41 37 24 37 C 7 37 7 11 24 11 Z|M 24 17 L 24 25 L 30 29"},
        {"automation","Сценарии","M 14 15 L 33 24 L 14 34|M 14 11 C 20 11 20 19 14 19 C 8 19 8 11 14 11 Z M 33 20 C 39 20 39 28 33 28 C 27 28 27 20 33 20 Z M 14 30 C 20 30 20 38 14 38 C 8 38 8 30 14 30 Z"}
    };
    static String[] find(String id){for(String[] icon:ALL)if(icon[0].equals(id))return icon;return null;}
    static boolean valid(String id){return find(id)!=null;}
    static String resolve(String category,String selected){return valid(selected)?selected:valid(category)?category:"apps";}
    static org.json.JSONArray json()throws org.json.JSONException{org.json.JSONArray result=new org.json.JSONArray();for(String[] icon:ALL)result.put(new org.json.JSONObject().put("id",icon[0]).put("label",icon[1]).put("path",icon[2]));return result;}
    private CategoryIcons(){}
}
