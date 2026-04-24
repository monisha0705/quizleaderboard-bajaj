import java.net.URI;
import java.net.http.*;
import java.util.*;

public class QuizSolver {

    static String BASE_URL = "https://devapigw.vidalhealthtpa.com/srm-quiz-task";
    static String REG_NO = "RA2311030020066"; // change if needed

    public static void main(String[] args) throws Exception {

        HttpClient client = HttpClient.newHttpClient();

        Set<String> seen = new HashSet<>();
        Map<String, Integer> scores = new HashMap<>();

        for (int i = 0; i < 10; i++) {

            String url = BASE_URL + "/quiz/messages?regNo=" + REG_NO + "&poll=" + i;

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .GET()
                    .build();

            HttpResponse<String> response =
                    client.send(request, HttpResponse.BodyHandlers.ofString());

            String body = response.body();

            System.out.println("\nPoll " + i + " Response:");
            System.out.println(body);

            String[] parts = body.split("\\{");

            for (String p : parts) {
                if (p.contains("roundId")) {

                    String roundId = extract(p, "roundId");
                    String participant = extract(p, "participant");

                    int score;
                    try {
                        score = Integer.parseInt(extract(p, "score"));
                    } catch (Exception e) {
                        continue; // skip invalid entries
                    }

                    String key = roundId + "|" + participant;

                    if (!seen.contains(key)) {
                        seen.add(key);

                        scores.put(participant,
                                scores.getOrDefault(participant, 0) + score);
                    }
                }
            }

            Thread.sleep(5000); // required delay
        }

        // Sort leaderboard
        List<Map.Entry<String, Integer>> list =
                new ArrayList<>(scores.entrySet());

        list.sort((a, b) -> b.getValue() - a.getValue());

        int total = 0;

        System.out.println("\nLeaderboard:");
        for (Map.Entry<String, Integer> e : list) {
            System.out.println(e.getKey() + " : " + e.getValue());
            total += e.getValue();
        }

        System.out.println("Total: " + total);

        // Build JSON payload
        StringBuilder json = new StringBuilder();
        json.append("{\"regNo\":\"").append(REG_NO).append("\",\"leaderboard\":[");

        for (int i = 0; i < list.size(); i++) {
            var e = list.get(i);
            json.append("{\"participant\":\"")
                .append(e.getKey())
                .append("\",\"totalScore\":")
                .append(e.getValue())
                .append("}");
            if (i < list.size() - 1) json.append(",");
        }

        json.append("]}");

        // Submit result
        HttpRequest post = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/quiz/submit"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.toString()))
                .build();

        HttpResponse<String> res =
                client.send(post, HttpResponse.BodyHandlers.ofString());

        System.out.println("\nFinal Response:");
        System.out.println(res.body());
    }

    // Safe extraction method
    static String extract(String s, String key) {
        int i = s.indexOf(key);
        if (i == -1) return "";

        int start = s.indexOf(":", i) + 1;

        int end = start;
        while (end < s.length() &&
              (Character.isDigit(s.charAt(end)) ||
               Character.isLetter(s.charAt(end)) ||
               s.charAt(end) == '\"')) {
            end++;
        }

        return s.substring(start, end)
                .replace("\"", "")
                .replace("}", "")
                .trim();
    }
}
