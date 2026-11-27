package app.adaptivetv.launcher;

/** Chooses an available system route. Opening that route is never proof of assignment. */
final class HomeSupport {
    enum Route { ALREADY_HOME, REQUEST_ROLE, HOME_SETTINGS, GENERAL_SETTINGS, UNAVAILABLE }
    private HomeSupport() {}
    static Route route(boolean ours, boolean roleAvailable, boolean homeSettings, boolean generalSettings) {
        if (ours) return Route.ALREADY_HOME;
        if (roleAvailable) return Route.REQUEST_ROLE;
        if (homeSettings) return Route.HOME_SETTINGS;
        if (generalSettings) return Route.GENERAL_SETTINGS;
        return Route.UNAVAILABLE;
    }
    static String status(boolean ours, boolean known, boolean roleHeld) {
        if (ours) return "Adaptive TV назначен домашним экраном";
        if (roleHeld) return "Роль HOME выдана, но текущее назначение требует уточнения";
        if (known) return "Домашним экраном выбрано другое приложение";
        return "Система не сообщила однозначный домашний экран";
    }
}
