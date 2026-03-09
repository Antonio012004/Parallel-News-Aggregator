
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class Main {
    public static void main(String[] args) {
        int numThreads = Integer.parseInt(args[0]);
        String articles = args[1];
        String input = args[2];

        List<String> jsonList = new ArrayList<>();
        Data data = null;

        try {
            List<String> categories = new ArrayList<>();
            List<String> languages = new ArrayList<>();
            List<String> linkWords = new ArrayList<>();

            loadInputs(input, languages, categories, linkWords);
            jsonList.addAll(readArticleFiles(articles));

            data = new Data(categories, languages, linkWords);

        } catch (Exception e) {
            e.printStackTrace();
            System.exit(0);
        }

        if (jsonList.isEmpty()) {
            System.exit(0);
        } else {
            ExecutorService executor = Executors.newFixedThreadPool(numThreads);

            for (String jsonFile : jsonList) {
                executor.execute(new Task(jsonFile, data));
            }

            executor.shutdown();
            try {
                if (!executor.awaitTermination(60, TimeUnit.MINUTES)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException e) {
                executor.shutdownNow();
            }

            try {
                writeAllArticles(data);
                writeGroupFiles(data.getArticlesCategory(), data.getCategories(), true);
                writeGroupFiles(data.getArticlesLanguage(), data.getLanguages(), false);
                writeKeywordsCountFile(data);
                writeReportsFile(data);
            } catch (IOException e) {
               System.out.println(e.getMessage());
            }
        }
    }

    private static void writeReportsFile(Data data) throws IOException {
        List<String> reports = new ArrayList<>();

        int duplicates = data.getDuplicatesCount().get();
        reports.add("duplicates_found - " + duplicates);

        int uniqueCount = data.getUniqueArticles().size();
        reports.add("unique_articles - " + uniqueCount);

        Map.Entry<String, AtomicInteger> bestAuthor = findTopVal(data.getAuthorsCount());
        reports.add("best_author - " + bestAuthor.getKey() + " "+ bestAuthor.getValue().get());
        Map.Entry<String, AtomicInteger> topLanguage = findTopVal(data.getLanguageCount());
        reports.add("top_language - " + topLanguage.getKey() + " " + topLanguage.getValue().get());
        Map.Entry<String, AtomicInteger> topCategory = findTopVal(data.getCategoryCount());
        reports.add("top_category - " + topCategory.getKey() + " " + topCategory.getValue());
        Article mostRecent = findMostRecent(data);
        reports.add("most_recent_article - " + mostRecent.getPublished() + " " + mostRecent.getUrl());
        Map.Entry<String, Set<String>> topKeyword = findTopKeyword(data);
        reports.add("top_keyword_en - " + topKeyword.getKey() + " " + topKeyword.getValue().size());
        Path out = Paths.get("reports.txt");
        Files.write(out, reports);

    }
    private static <K> Map.Entry<K, AtomicInteger> findTopVal(Map<K, AtomicInteger> map) {
        Map.Entry<K, AtomicInteger> maxEntry = null;

        for (Map.Entry<K, AtomicInteger> entry : map.entrySet()) {
            if (maxEntry == null) {
                maxEntry = entry;
                continue;
            }

            int current = entry.getValue().get();
            int best = maxEntry.getValue().get();

            if (current > best) {
                maxEntry = entry;
            } else if (current == best) {
                if (entry.getKey().toString().compareTo(maxEntry.getKey().toString()) < 0) {
                    maxEntry = entry;
                }
            }
        }
        return maxEntry;

    }
    private static Map.Entry<String, Set<String>> findTopKeyword(Data data) {
        Map.Entry<String, Set<String>> maxEntry = null;

        for (var entry : data.getEngKeyWords().entrySet()) {

            if (maxEntry == null) {
                maxEntry = entry;
                continue;
            }

            int currentSize = entry.getValue().size();
            int bestSize = maxEntry.getValue().size();

            if (currentSize > bestSize) {
                maxEntry = entry;
            }
            else if (currentSize == bestSize &&
                    entry.getKey().compareTo(maxEntry.getKey()) < 0) {
                maxEntry = entry;
            }
        }

        return maxEntry;
    }

    private static Article findMostRecent(Data data) {
        Article maxArticle = null;

        for (Article article : data.getUniqueArticles().values()) {

            if (maxArticle == null) {
                maxArticle = article;
                continue;
            }

            int cmp = article.getPublished().compareTo(maxArticle.getPublished());

            if (cmp > 0) {
                maxArticle = article;
            } else if (cmp == 0) {
                if (article.getUuid().compareTo(maxArticle.getUuid()) > 0) {
                    maxArticle = article;
                }
            }
        }

        return maxArticle;
    }
    private static void writeKeywordsCountFile(Data data) throws IOException {
        List<Map.Entry<String, Set<String>>> keywordEntries = new ArrayList<>(data.getEngKeyWords().entrySet());
        List<Map.Entry<String, Set<String>>> filtered = new ArrayList<>();
        for (Map.Entry<String, Set<String>> entry : keywordEntries) {
            if (!entry.getValue().isEmpty()) {
                filtered.add(entry);
            }
        }
        filtered.sort((e1, e2) -> {
            int cmp = Integer.compare(e2.getValue().size(), e1.getValue().size());
            if (cmp != 0) return cmp;
            return e1.getKey().compareTo(e2.getKey());
        });

        List<String> lines = new ArrayList<>();
        for (Map.Entry<String, Set<String>> entry : filtered) {
            lines.add(entry.getKey() + " " + entry.getValue().size());
        }
        Path out = Paths.get("keywords_count.txt");
        Files.write(out, lines);
    }

    private static void writeGroupFiles(Map<String, ? extends Set<String>> articlesMap, List<String> validKeys, boolean isCategory) throws IOException {
        for(String key : validKeys) {
            String mapKey = key;
            if(isCategory) {
                mapKey = key.replaceAll(",", "").replaceAll("\\s+", "_");
            }
            Set <String> uuids = articlesMap.get(mapKey);
            if(uuids != null && !uuids.isEmpty()) {
                List<String> sortedUuids = new ArrayList<>(uuids);
                sortedUuids.sort(String::compareTo);

                String filename = mapKey + ".txt";
                Path out = Paths.get(filename);
                Files.write(out, sortedUuids);
            }
        }
    }

    private static void writeAllArticles(Data data) throws IOException {
        List<SimpleArticleData> outData = new ArrayList<>();
        for (Article a : data.getUniqueArticles().values()) {
            outData.add(new SimpleArticleData(a.getUuid(), a.getPublished()));
        }

        outData.sort((a, b) -> {
            int cmp = b.getPublished().compareTo(a.getPublished()); // desc
            if (cmp != 0) return cmp;
            return a.getUuid().compareTo(b.getUuid());
        });

        List<String> lines = new ArrayList<>();
        for (SimpleArticleData d : outData) {
            lines.add(d.getUuid() + " " + d.getPublished());
        }
        Files.write(Paths.get("all_articles.txt"), lines);
    }


    private static void loadInputs(String input, List<String> languages, List<String> categories, List<String> linkWords) throws IOException {
        List<String> lines = Files.readAllLines(Paths.get(input));
        Path base = Paths.get(input).getParent();
        loadListFromFile(base.resolve(lines.get(1)).toString(), languages);
        loadListFromFile(base.resolve(lines.get(2)).toString(), categories);
        loadListFromFile(base.resolve(lines.get(3)).toString(), linkWords);
    }

    private static List<String> readArticleFiles(String articlesPath) throws IOException {

        List<String> jsonPaths = new ArrayList<>();
        List<String> lines = Files.readAllLines(Paths.get(articlesPath));

        if (lines.isEmpty()) {
            return jsonPaths;
        }

        int numFiles = Integer.parseInt(lines.get(0).trim());
        for (int i = 1; i <= numFiles && i < lines.size(); i++) {
            Path base = Paths.get(articlesPath).getParent();
            String json = base.resolve(lines.get(i).trim()).normalize().toString();
            jsonPaths.add(json);
        }

        return jsonPaths;
    }

    private static void loadListFromFile(String filePath, List<String> targetList) throws IOException {
        List<String> lines = Files.readAllLines(Paths.get(filePath));

        if (lines.isEmpty()) {
            return;
        }

        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (!line.isEmpty()) {
                targetList.add(line);
            }
        }
    }

    private static class SimpleArticleData {
        private final String uuid;
        private final String published;
        public SimpleArticleData(String uuid, String published) {
            this.uuid = uuid;
            this.published = published;
        }

        public String getUuid() { return uuid; }
        public String getPublished() { return published; }
    }
}
