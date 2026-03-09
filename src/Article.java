
public class Article {
    private final String uuid;
    private final String title;
    private final String author;
    private final String url;
    private final String text;
    private final String published;
    private final String language;
    private final String[] categories;
    public Article(String uuid, String title, String author, String url, String text,
                   String published, String language, String[] categories) {
        this.uuid = uuid;
        this.title = title;
        this.author = author;
        this.url = url;
        this.text = text;
        this.published = published;
        this.language = language;
        this.categories = categories;
    }

    public String getUuid() {
        return uuid;
    }

    public String getTitle() {
        return title;
    }

    public String getAuthor() {
        return author;
    }

    public String getUrl() {
        return url;
    }

    public String getText() {
        return text;
    }

    public String getPublished() {
        return published;
    }

    public String getLanguage() {
        return language;
    }

    public String[] getCategories() {
        return categories;
    }
}