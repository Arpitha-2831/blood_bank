
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

public class BloodBankServer {

    private static final List<String> donors = Collections.synchronizedList(new ArrayList<>());

    public static void main(String[] args) throws Exception {
        int port = 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/", exchange -> {
            sendPage(exchange, renderMainPage(null, null));
        });

        server.createContext("/add", exchange -> {
            if (!exchange.getRequestMethod().equalsIgnoreCase("POST")) {
                redirect(exchange, "/");
                return;
            }

            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> form = parseQuery(body);

            String name = form.getOrDefault("name", "").trim();
            String blood = form.getOrDefault("blood", "").trim();

            if (name.isEmpty() || blood.isEmpty()) {
                sendPage(exchange, renderMainPage("Please fill all fields!", "error"));
                return;
            }

            String entry = name + " - " + blood;

            synchronized (donors) {
                if (donors.contains(entry)) {
                    sendPage(exchange, renderMainPage("Donor already exists!", "error"));
                    return;
                }
                donors.add(entry);
            }
            sendPage(exchange, renderMainPage("✔ Donor Added Successfully!", "success"));
        });

        server.createContext("/delete", exchange -> {
            String query = exchange.getRequestURI().getQuery();
            Map<String, String> params = parseQuery(query);

            String donor = params.get("d");

            if (donor != null) {
                synchronized (donors) {
                    donors.remove(donor);
                }
                sendPage(exchange, renderMainPage("❌ Donor Deleted Successfully!", "success"));
                return;
            }
            sendPage(exchange, renderMainPage("Delete Failed!", "error"));
        });

        System.out.println("Server running → http://localhost:8080/");
        server.start();
    }

    private static String renderMainPage(String msg, String type) {
        StringBuilder page = new StringBuilder();

        page.append("""
        <!DOCTYPE html>
        <html>
        <head>
            <meta charset='UTF-8'>
            <title>Blood Bank Management System</title>
            <style>
                body {
                    margin:0;
                    padding:0;
                    background:#ffe6e6;
                    font-family:Arial;
                }
                .container {
                    width:800px;
                    margin:30px auto;
                    background:white;
                    padding:20px;
                    border-radius:12px;
                    box-shadow:0 0 18px rgba(0,0,0,0.2);
                }
                h1 {
                    text-align:center;
                    color:#990000;
                }
                label { font-weight:bold; }
                input {
                    width:100%;
                    padding:10px;
                    margin:8px 0;
                    border-radius:6px;
                    border:1px solid #aaa;
                }
                button {
                    width:100%;
                    padding:12px;
                    border:none;
                    border-radius:6px;
                    font-size:16px;
                    color:white;
                    background:#d60000;
                }
                button:hover {
                    background:#a10000;
                    cursor:pointer;
                }
                table {
                    width:100%;
                    border-collapse:collapse;
                    margin-top:20px;
                }
                th, td {
                    padding:10px;
                    border:1px solid #ccc;
                    text-align:center;
                }
                th { background:#ffcccc; }
                .msg-success {
                    background:#d4ffd4;
                    padding:10px;
                    border-radius:6px;
                    color:green;
                    font-weight:bold;
                    margin-bottom:10px;
                }
                .msg-error {
                    background:#ffd4d4;
                    padding:10px;
                    border-radius:6px;
                    color:#b30000;
                    font-weight:bold;
                    margin-bottom:10px;
                }
                a.delete-btn {
                    background:#ff4d4d;
                    padding:6px 10px;
                    border-radius:6px;
                    color:white;
                    text-decoration:none;
                }
                a.delete-btn:hover {
                    background:#cc0000;
                }
            </style>
        </head>
        <body>
            <div class='container'>
                <h1>Blood Bank Management System</h1>
        """);

        if (msg != null) {
            page.append("<div class='")
                .append(type.equals("error") ? "msg-error" : "msg-success")
                .append("'>")
                .append(msg)
                .append("</div>");
        }

        page.append("""
                <form action='/add' method='post'>
                    <label>Donor Name:</label>
                    <input type='text' name='name' required>

                    <label>Blood Group:</label>
                    <input type='text' name='blood' required>

                    <button type='submit'>Add Donor</button>
                </form>

                <h2 style='margin-top:30px;color:#990000;'>All Donors</h2>
                <table>
                    <tr>
                        <th>Name - Blood Group</th>
                        <th>Delete</th>
                    </tr>
        """);

        synchronized (donors) {
            if (donors.isEmpty()) {
                page.append("<tr><td colspan='2'>No donors added yet.</td></tr>");
            } else {
                for (String d : donors) {
                    page.append("<tr>")
                        .append("<td>").append(d).append("</td>")
                        .append("<td><a class='delete-btn' href='/delete?d=")
                        .append(URLEncoder.encode(d, StandardCharsets.UTF_8))
                        .append("'>Delete</a></td>")
                        .append("</tr>");
                }
            }
        }

        page.append("""
                </table>
            </div>
        </body>
        </html>
        """);

        return page.toString();
    }

    private static void sendPage(HttpExchange ex, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(200, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }

    private static void redirect(HttpExchange ex, String path) throws IOException {
        ex.getResponseHeaders().add("Location", path);
        ex.sendResponseHeaders(302, -1);
        ex.close();
    }

    private static Map<String, String> parseQuery(String query) {
        Map<String, String> map = new HashMap<>();
        if (query == null) return map;

        for (String pair : query.split("&")) {
            int idx = pair.indexOf("=");
            try {
                String key = URLDecoder.decode(pair.substring(0, idx), "UTF-8");
                String value = URLDecoder.decode(pair.substring(idx + 1), "UTF-8");
                map.put(key, value);
            } catch (Exception ignored) { }
        }
        return map;
    }
}
