import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class Data {
    private List<String> categories;
    private List<String> languages;
    private Set<String> linkWords;
    private ConcurrentHashMap<String, Article> uniqueArticles;
    private ConcurrentHashMap<String, String> titleToUuid;
    private AtomicInteger duplicatesCount;
    private ConcurrentHashMap<String, Set<String>> articlesCategory;
    private ConcurrentHashMap<String, Set<String>> articlesLanguage;
    private ConcurrentHashMap<String, Set<String>> engKeyWords;
    private ConcurrentHashMap<String, AtomicInteger> authorsCount;
    private ConcurrentHashMap<String, AtomicInteger> languageCount;
    private ConcurrentHashMap<String, AtomicInteger> categoryCount;
    public Data(List<String> categories, List<String> languages, List<String> linkWords) {
        this.categories = categories;
        this.languages = languages;
        this.linkWords = Collections.newSetFromMap(new ConcurrentHashMap<>());
        this.linkWords.addAll(linkWords);
        this.uniqueArticles = new ConcurrentHashMap<>();
        this.titleToUuid = new ConcurrentHashMap<>();
        this.duplicatesCount = new AtomicInteger(0);
        this.articlesCategory = new ConcurrentHashMap<>();
        this.articlesLanguage = new ConcurrentHashMap<>();
        this.engKeyWords = new ConcurrentHashMap<>();
        this.authorsCount = new ConcurrentHashMap<>();
        this.languageCount = new ConcurrentHashMap<>();
        this.categoryCount = new ConcurrentHashMap<>();
    }

    public List<String> getCategories() {
        return categories;
    }

    public Set<String> getLinkWords() {
        return linkWords;
    }

    public List<String> getLanguages() {
        return languages;
    }

    public ConcurrentHashMap<String, Article> getUniqueArticles() {
        return uniqueArticles;
    }

    public ConcurrentHashMap<String, String> getTitleToUuid() {
        return titleToUuid;
    }

    public AtomicInteger getDuplicatesCount() {
        return duplicatesCount;
    }

    public ConcurrentHashMap<String, Set<String>> getArticlesCategory() {
        return articlesCategory;
    }

    public ConcurrentHashMap<String, Set<String>> getArticlesLanguage() {
        return articlesLanguage;
    }

    public ConcurrentHashMap<String, Set<String>> getEngKeyWords() {
        return engKeyWords;
    }

    public ConcurrentHashMap<String, AtomicInteger> getAuthorsCount() {
        return authorsCount;
    }

    public ConcurrentHashMap<String, AtomicInteger> getLanguageCount() {
        return languageCount;
    }

    public ConcurrentHashMap<String, AtomicInteger> getCategoryCount() {
        return categoryCount;
    }

}
