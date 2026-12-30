package app.chatgptreset;

/** What the app can tell with a notification. The person can switch each one off. */
enum Alert {
    PROMISED("promised", "Сброс обещан"),
    SOON("soon", "За час до сброса"),
    CAME("came", "Сброс прошёл"),
    UPDATE("update", "Новая версия приложения");

    final String key, title;

    Alert(String key, String title) {
        this.key = key;
        this.title = title;
    }
}
