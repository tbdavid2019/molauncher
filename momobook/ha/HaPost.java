import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import javax.net.ssl.*;

/**
 * Home Assistant HTTPS REST client with certificate SHA-256 pinning for app_process:
 *   CLASSPATH=hapost.dex app_process /system/bin HaPost <config_dir> <entity_id> [JSON]
 * Config directory must contain `url`, `token`, and `pin` (lowercase SHA-256 hex of leaf cert DER).
 */
public class HaPost {
    public static void main(String[] a) throws Exception {
        if (a.length != 2 && a.length != 3) {
            System.err.println("Usage: HaPost <config_dir> <entity_id> [JSON]");
            System.exit(2);
        }
        boolean get = a.length == 2;
        String url = read(a[0], "url").replaceAll("/+$", "");
        String token = read(a[0], "token");
        final String pin = read(a[0], "pin").toLowerCase();

        TrustManager tm = new X509TrustManager() {
            public void checkClientTrusted(X509Certificate[] c, String t) {}
            public void checkServerTrusted(X509Certificate[] c, String t) throws java.security.cert.CertificateException {
                try {
                    String h = hex(MessageDigest.getInstance("SHA-256").digest(c[0].getEncoded()));
                    if (!h.equals(pin)) throw new java.security.cert.CertificateException("Certificate pin mismatch: " + h);
                } catch (java.security.NoSuchAlgorithmException e) {
                    throw new java.security.cert.CertificateException(e);
                }
            }
            public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
        };
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(null, new TrustManager[]{tm}, null);

        HttpsURLConnection c = (HttpsURLConnection) new URL(url + "/api/states/" + a[1]).openConnection();
        c.setSSLSocketFactory(ctx.getSocketFactory());
        c.setHostnameVerifier((h, s) -> true);
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setRequestProperty("Authorization", "Bearer " + token);
        if (get) {
            c.setRequestMethod("GET");
        } else {
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            try (OutputStream o = c.getOutputStream()) {
                o.write(a[2].getBytes(StandardCharsets.UTF_8));
            }
        }
        int code = c.getResponseCode();
        if (get && code == 200) {
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) b.write(buf, 0, n);
            }
            System.out.println(new String(b.toByteArray(), StandardCharsets.UTF_8));
        } else {
            System.out.println(a[1] + " " + code);
        }
        System.exit(code == 200 || code == 201 ? 0 : 1);
    }

    private static String read(String dir, String name) throws IOException {
        return new String(Files.readAllBytes(Paths.get(dir, name)), StandardCharsets.UTF_8).trim();
    }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x));
        return s.toString();
    }
}
