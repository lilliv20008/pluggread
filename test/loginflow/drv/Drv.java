import com.yg.lightread.*;

/** 模拟 App 的登录动作：打开登录页(取验证码) -> 用户照图输入 -> 提交。 */
public class Drv {

    static String readCode() throws Exception {
        java.io.BufferedReader r = new java.io.BufferedReader(
                new java.io.InputStreamReader(new java.io.FileInputStream(System.getProperty("code.file", "code.txt")), "UTF-8"));
        String c = r.readLine().trim();
        r.readLine();
        r.close();
        return c;
    }

    static void show(String tag, Wenku.LoginResult r) {
        System.out.println("[" + tag + "] ok=" + r.ok + " retryCaptcha=" + r.retryCaptcha
                + " user=" + r.user + " msg=" + r.message);
    }

    public static void main(String[] a) throws Exception {
        String base = a[0];
        String sc = a.length > 1 ? a[1] : "ok";
        Store.get(null).setSiteBase(base);
        Store.get(null).setCookie("");

        Wenku.LoginForm f = Wenku.openLogin();
        System.out.println("action=" + f.action);
        System.out.println("captchaUrl=" + f.captchaUrl + " charset=" + f.charset
                + " hidden=" + f.hidden + " hasCaptcha=" + f.hasCaptcha + " usecookie=" + f.hasUseCookie);
        System.out.println("image bytes=" + (f.image == null ? "null" : "" + f.image.length));

        String code = readCode();
        System.out.println("user reads code=" + code);

        if (sc.equals("ok")) {
            show("right-code", Wenku.submit(f, "testuser", "testpass", code));
        } else if (sc.equals("badcode")) {
            show("wrong-code", Wenku.submit(f, "testuser", "testpass", "zzzz"));
            Wenku.reloadCaptcha(f);
            String c2 = readCode();
            show("after-reload", Wenku.submit(f, "testuser", "testpass", c2));
        } else if (sc.equals("badpass")) {
            show("wrong-pass", Wenku.submit(f, "testuser", "nope", code));
        } else if (sc.equals("reload3")) {
            for (int i = 0; i < 3; i++) { Wenku.reloadCaptcha(f); code = readCode(); }
            show("after-3-reloads", Wenku.submit(f, "testuser", "testpass", code));
        }
        System.out.println("cookie=" + Store.get(null).cookie());
        System.out.println("userName=" + Store.get(null).userName());
    }
}
