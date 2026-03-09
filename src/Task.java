import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.core.JsonFactory;
import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public class Task implements Runnable {
    private static final String DUPLICATE = "DUPLICATE";

    private static final ObjectMapper mapper = new ObjectMapper(new JsonFactory());
    private static final int LOCK_COUNT = 1000;
    private static final Object[] LOCKS = new Object[LOCK_COUNT];

    static {
        for (int i = 0; i < LOCK_COUNT; i++) {
            LOCKS[i] = new Object();
        }
    }

    private static int getLockIndex(String title) {
        return Math.abs(title.hashCode() % LOCK_COUNT);
    }

    private String filePath;
    private Data data;

    public Task(String filePath, Data data) {
        this.filePath = filePath;
        this.data = data;
    }

    public void run() {
        try {
            JsonNode rootNode = mapper.readTree(new File(filePath));
            JsonNode articles = rootNode.isArray() ? rootNode : rootNode.get("posts");

            if(articles != null && articles.isArray()) {
                for (JsonNode article : articles) {
                    proccessArticle(article);
                }
            } else if (rootNode.isObject() &&  rootNode.get("uuid") != null) {
                proccessArticle(rootNode);
            }
        } catch (IOException e) {
            System.out.println(e.getMessage());
        }
    }

    public void proccessArticle(JsonNode article) {
        if (!article.has("uuid") || !article.has("title")) return;

        String uuid = article.get("uuid").asText();
        String title = article.get("title").asText();

        if(uuid == null || title == null || title.trim().isEmpty() || uuid.trim().isEmpty()) {
            return;
        }

        Article article1;
        try {
            String author = article.get("author").asText();
            String url = article.get("url").asText();
            String text = article.get("text").asText();
            String published = article.get("published").asText();
            String language = article.get("language").asText();
            JsonNode categories = article.get("categories");
            String [] categoriesArray = extractCategories(categories);

            article1 = new Article(uuid, title, author, url, text, published, language, categoriesArray);
        } catch (Exception e) {
            return;
        }

        if(!isDuplicate(article1)) {
            proccessUniqueArticle(article1);
        }
    }

    private String[] extractCategories(JsonNode categories) {
        if(categories == null) return new String[0];
        Set<String> categoriesSet = new HashSet<>();
        for (JsonNode category : categories) {
            categoriesSet.add(category.asText());
        }
        return categoriesSet.toArray(new String[0]);
    }

    private boolean isDuplicate(Article article) {
        String uuid = article.getUuid();
        String title = article.getTitle();
        ConcurrentHashMap<String, Article> uniqueArticles = data.getUniqueArticles();
        ConcurrentHashMap<String, String> titleToUuid = data.getTitleToUuid();
        AtomicInteger duplicateCount = data.getDuplicatesCount();
        Article existingUuid = uniqueArticles.putIfAbsent(uuid, article);

        if (existingUuid != null) {
            String titleDup = existingUuid.getTitle();

            int idx1 = getLockIndex(title);
            int idx2 = getLockIndex(titleDup);
            Object lock1 = LOCKS[Math.min(idx1, idx2)];
            Object lock2 = LOCKS[Math.max(idx1, idx2)];

            synchronized (lock1) {
                synchronized (lock2) {
                    boolean removed = uniqueArticles.remove(uuid, existingUuid);
                    if (removed) {
                        removeArticle(existingUuid);
                        titleToUuid.put(existingUuid.getTitle(), DUPLICATE);
                    } else {
                        titleToUuid.put(existingUuid.getTitle(), DUPLICATE);
                    }

                    titleToUuid.put(title, DUPLICATE);
                    duplicateCount.addAndGet(2);
                }
            }
            return true;
        }

        int idx = getLockIndex(title);

        synchronized (LOCKS[idx]) {
            String existingUuidForTitle = titleToUuid.get(title);
            if (existingUuidForTitle == null) {
                titleToUuid.put(title, uuid);
                return false;
            }

            if (DUPLICATE.equals(existingUuidForTitle)) {
                uniqueArticles.remove(uuid, article);
                duplicateCount.getAndIncrement();
                return true;
            }

            String otherUuid = existingUuidForTitle;
            Article existingOriginal = uniqueArticles.remove(otherUuid);
            if (existingOriginal != null) {
                removeArticle(existingOriginal);
            }

            uniqueArticles.remove(uuid, article);
            titleToUuid.put(title, DUPLICATE);
            duplicateCount.addAndGet(2);
            return true;
        }
    }

    private void removeArticle(Article article) {
        String uuid = article.getUuid();

        data.getAuthorsCount().computeIfPresent(article.getAuthor(), (k, count) -> {
            count.decrementAndGet();
            return count.get() == 0 ? null : count;
        });

        data.getLanguageCount().computeIfPresent(article.getLanguage(), (k, count) -> {
            count.decrementAndGet();
            return count.get() == 0 ? null : count;
        });

        for (String category : article.getCategories()) {
            String normalized = category.replaceAll(",", "").replaceAll("\\s+", "_");
            data.getCategoryCount().computeIfPresent(normalized, (k, count) -> {
                count.decrementAndGet();
                return count.get() == 0 ? null : count;
            });
        }

        String language = article.getLanguage();
        if (data.getLanguages().contains(language)) {
            data.getArticlesLanguage().computeIfPresent(language, (k, set) -> {
                set.remove(uuid);
                return set.isEmpty() ? null : set;
            });
        }

        for (String category : article.getCategories()) {
            if (data.getCategories().contains(category)) {
                String normalized = category.replaceAll(",", "").replaceAll("\\s+", "_");
                data.getArticlesCategory().computeIfPresent(normalized, (k, set) -> {
                    set.remove(uuid);
                    return set.isEmpty() ? null : set;
                });
            }
        }
        if ("english".equalsIgnoreCase(article.getLanguage())) {
            removeKeywords(uuid, article.getText());
        }
    }

    private void removeKeywords(String uuid, String text) {
        String lowerText = text.toLowerCase();
        String[] rawWords = lowerText.split("\\s+");
        ConcurrentHashMap<String, Set<String>> keywordToArticles = data.getEngKeyWords();

        for (String rawWord : rawWords) {
            String word = rawWord.replaceAll("[^a-z]", "");
            if (word.isEmpty()) continue;
            Set<String> set = keywordToArticles.get(word);
            if (set != null) {
                set.remove(uuid);
            }
        }
    }

    private void proccessUniqueArticle(Article article) {
        if (!data.getUniqueArticles().containsKey(article.getUuid())) {
            return;
        }

        data.getAuthorsCount().computeIfAbsent(article.getAuthor(), k -> new AtomicInteger(0)).incrementAndGet();
        data.getLanguageCount().computeIfAbsent(article.getLanguage(), k -> new AtomicInteger(0)).incrementAndGet();

        if(data.getLanguages().contains(article.getLanguage())) {
            updateArticleGrouping(data.getArticlesLanguage(), article.getLanguage(), article.getUuid());
        }

        for(String category : article.getCategories()) {
            if(data.getCategories().contains(category)) {
                String normalized = category.replaceAll(",", "").replaceAll("\\s+", "_");
                updateArticleGrouping(data.getArticlesCategory(), normalized, article.getUuid());
                data.getCategoryCount().computeIfAbsent(normalized, k -> new AtomicInteger(0)).incrementAndGet();
            }
        }

        if("english".equalsIgnoreCase(article.getLanguage())) {
            proccessKeyWords(article.getUuid(), article.getText());
        }
    }

    private void updateArticleGrouping(ConcurrentHashMap<String, Set<String>> map, String key, String uuid) {
        map.computeIfAbsent(key, k -> ConcurrentHashMap.newKeySet()).add(uuid);
    }

    private void proccessKeyWords(String uuid, String text) {
        Set<String> linkWords = data.getLinkWords();
        ConcurrentHashMap<String, Set<String>> keywordToArticles = data.getEngKeyWords();
        String lowerText = text.toLowerCase();
        String[] rawWords = lowerText.split("\\s+");

        for (String rawWord : rawWords) {
            String word = rawWord.replaceAll("[^a-z]", "");

            if (word.isEmpty()) continue;
            if (linkWords.contains(word)) continue;

            Set<String> wordSet = keywordToArticles.computeIfAbsent(word, k -> ConcurrentHashMap.newKeySet());
            wordSet.add(uuid);
            if (!data.getUniqueArticles().containsKey(uuid)) {
                wordSet.remove(uuid);
                return;
            }
        }
    }
}