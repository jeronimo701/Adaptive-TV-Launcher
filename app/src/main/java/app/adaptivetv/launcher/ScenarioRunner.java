package app.adaptivetv.launcher;

/** Single foreground-aware run. No shell, Accessibility, arbitrary intents or hidden VPN toggles. */
final class ScenarioRunner {
    interface Host {
        long now(); boolean foreground(); boolean vpn();
        boolean launch(String app); void post(Runnable task, long delay); void remove(Runnable task);
        void changed(String state, String message);
        default int connectVpn(){return 0;}
        default String vpnError(){return "Выберите VPN в настройках";}
    }
    private final Host host;
    private Scenario scenario;
    private String target, state = "idle", message = "Сценарий не запущен";
    private int index, generation;
    private boolean waitingExternal, sawBackground;
    private Runnable pending;
    ScenarioRunner(Host host) { this.host = host; }
    boolean active() { return state.equals("running") || state.equals("delay") || state.equals("vpn") || state.equals("return"); }
    String state() { return state; } String message() { return message; }
    void start(Scenario scenario, String target) {
        cancel(); this.scenario = scenario; this.target = target; index = 0; waitingExternal = false; sawBackground = false;
        if (!host.foreground()) { emit("failed", "Вернитесь на главный экран для запуска сценария"); return; }
        emit("running", scenario.name); schedule(this::advance, 0);
    }
    void cancel() { generation++; if (pending != null) host.remove(pending); pending = null; if (active()) emit("cancelled", "Сценарий отменён"); }
    void foregroundChanged(boolean foreground) {
        if (!foreground) sawBackground = true;
        if (foreground && state.equals("return") && (!waitingExternal || sawBackground)) { waitingExternal = false; schedule(this::advance, 0); }
    }
    void resume() {
        if (host.foreground() && state.equals("return")) { waitingExternal = false; schedule(this::advance, 0); }
    }
    private void emit(String value, String text) { state = value; message = text; host.changed(value, text); }
    private void schedule(Runnable task, long delay) {
        if (pending != null) host.remove(pending);
        int run = generation;
        pending = () -> { pending = null; if (run != generation || !active()) return; try { task.run(); } catch (RuntimeException error) { fail("Не удалось выполнить шаг сценария"); } };
        host.post(pending, delay);
    }
    private void fail(String text) { if (pending != null) host.remove(pending); pending = null; emit("failed", text); }
    private void advance() {
        if (!active()) return;
        if (!host.foreground()) { waitingExternal = false; emit("return", "Вернитесь в лаунчер для продолжения"); return; }
        Scenario.Step step = scenario.steps.get(index);
        switch (step.type) {
            case "vpnConnect":
                int result=host.connectVpn();if(result==0){fail(host.vpnError());break;}index++;
                if(result==1){waitingExternal=true;sawBackground=false;emit("return","Подключите VPN в выбранном клиенте и вернитесь в лаунчер");}else advance();break;
            case "app":
                waitingExternal = true; sawBackground = false; index++;
                emit("return", "Откройте нужные настройки в приложении и вернитесь в лаунчер");
                if (!host.launch(step.app)) fail("Не удалось открыть промежуточное приложение: " + step.app);
                break;
            case "target":
                if (host.launch(target)) emit("completed", "Сценарий завершён: запрос запуска отправлен");
                else fail("Выбранное приложение недоступно");
                break;
            case "delay":
                emit("delay", "Ожидание " + step.ms / 1000f + " с · Назад — отмена");
                schedule(() -> { index++; advance(); }, step.ms); break;
            case "vpn":
                emit("vpn", "Ожидание подключения VPN · Назад — отмена"); waitVpn(host.now() + step.ms); break;
            default: fail("Неизвестный шаг");
        }
    }
    private void waitVpn(long deadline) {
        if (host.vpn()) { index++; advance(); }
        else if (host.now() >= deadline) fail("VPN не подключился за заданное время");
        else schedule(() -> waitVpn(deadline), Math.min(1000, deadline - host.now()));
    }
}
