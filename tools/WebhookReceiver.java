import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Local verification receiver. Run: java tools/WebhookReceiver.java */
public class WebhookReceiver {
    public static void main(String[] args) throws Exception {
        String secret = args.length > 0 ? args[0] : "test-secret-123";
        int port = args.length > 1 ? Integer.parseInt(args[1]) : 9090;
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/webhook-check", exchange -> {
            try {
                int status;
                String result;
                if (!"/webhook-check".equals(exchange.getRequestURI().getPath())) {
                    status = 404; result = "Not found";
                } else if (!"POST".equals(exchange.getRequestMethod())) {
                    status = 405; result = "Use POST";
                } else {
                    byte[] body = exchange.getRequestBody().readNBytes(1_048_577);
                    var mac = Mac.getInstance("HmacSHA256");
                    mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
                    String expected = "sha256=" + HexFormat.of().formatHex(mac.doFinal(body));
                    String actual = exchange.getRequestHeaders().getFirst("X-Webhook-Signature");
                    boolean valid = body.length <= 1_048_576 && actual != null
                        && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), actual.getBytes(StandardCharsets.UTF_8));
                    status = valid ? 200 : 401;
                    result = valid ? "Webhook received; signature verified" : "Invalid signature";
                }
                System.out.println("HTTP " + status + " " + result);
                byte[] response = result.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=UTF-8");
                exchange.sendResponseHeaders(status, response.length);
                exchange.getResponseBody().write(response);
            } catch (Exception ex) {
                exchange.sendResponseHeaders(500, -1);
            } finally {
                exchange.close();
            }
        });
        Runtime.getRuntime().addShutdownHook(new Thread(() -> server.stop(0)));
        server.start();
        System.out.println("Webhook receiver ready: http://127.0.0.1:" + port + "/webhook-check");
    }
}
