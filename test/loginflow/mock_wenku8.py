#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
jieqi 系（wenku8 同款）登录服务器的最小仿真：
- /login.php        渲染登录表单（表单 action 带 ?do=submit，验证码图片 src 由页面决定）
- /checkcode.php    生成 4 位校验码，写进 PHPSESSID 会话，返回 PNG
- POST /login.php?do=submit  校验会话里的校验码 + 账号密码
- POST /login.php             不是提交端点，只回显表单（jieqi 的行为）

会话与校验码绑定：图片是哪个会话发的，就必须用同一个会话提交。
"""
import http.server, socketserver, re, io, os, sys, threading, random, string, urllib.parse, json
from PIL import Image, ImageDraw

PORT = int(os.environ.get("PORT", "8799"))
CODE_FILE = os.environ.get("CODE_FILE", os.path.join(os.path.dirname(os.path.abspath(__file__)), "code.txt"))
LOG_FILE = os.environ.get("LOG_FILE", os.path.join(os.path.dirname(os.path.abspath(__file__)), "server.log"))

USER, PASS = "testuser", "testpass"

SESS = {}          # sid -> {"code": "ab12"}
LOCK = threading.Lock()
SHARED = {}        # CDN 共享缓存：别的用户/别的时刻取到的那张图
STALE = os.environ.get("STALE", "1") == "1"

def log(msg):
    with open(LOG_FILE, "a", encoding="utf-8") as f:
        f.write(msg + "\n")

def new_code():
    return "".join(random.choice("abcdefghijkmnpqrstuvwxyz23456789") for _ in range(4))

def code_png(text):
    img = Image.new("RGB", (96, 32), (238, 238, 242))
    d = ImageDraw.Draw(img)
    for i in range(6):
        d.line([(random.randint(0, 95), random.randint(0, 31)),
                (random.randint(0, 95), random.randint(0, 31))], fill=(150, 150, 160))
    d.text((12, 8), text, fill=(30, 30, 40))
    b = io.BytesIO()
    img.save(b, "PNG")
    return b.getvalue()

LOGIN_HTML = """<!DOCTYPE html><html><head>
<meta http-equiv="Content-Type" content="text/html; charset=gbk" />
<title>轻小说文库 - 用户登录</title></head><body>
<div class="main m_top"><b>轻小说文库</b>，欢迎您！[<a href="/login.php">登录</a>] or [<a href="/register.php">注册</a>]
<div class="fr"><a href="/login.php?">简体版</a></div></div>
<div id="centerl"><div id="content">
{err}
<form name="frmlogin" method="post" action="/login.php?do=submit">
 <table class="grid" width="260" align="center">
   <caption>用户登录</caption>
   <tr><td align="right">用户名/邮箱：</td>
       <td><input type="text" name="username" value="{user}" size="20" maxlength="30"></td></tr>
   <tr><td align="right">密　码：</td>
       <td><input type="password" name="password" size="20" maxlength="30"></td></tr>
   <tr><td align="right">验证码：</td>
       <td><input type="text" name="checkcode" size="8" maxlength="8">&nbsp;
       <img src="/checkcode.php" onclick="this.src='/checkcode.php?rand='+Math.random();"></td></tr>
   <tr><td align="right">有效期：</td>
       <td><select name="usecookie">
         <option value="0">不记住</option>
         <option value="86400">一天</option>
         <option value="315360000">一年</option></select></td></tr>
   <tr><td><input type="hidden" name="action" value="login"></td>
       <td><input type="submit" value=" 登 录 " name="submit"></td></tr>
 </table>
</form></div></div>
<div class="main m_foot">Copyright (c) 2015 www.wenku8.com</div>
</body></html>"""

BOOK_HTML = """<html><head><meta http-equiv="Content-Type" content="text/html; charset=gbk"><title>星海旅人_轻小说文库</title></head>
<body><div id="title">星海旅人</div>
<div class="info"><img src="http://img.wenku8.com/image/0/1/1s.jpg" width="120" height="160">
<p>作　者：铃原千夏</p><p>状　态：连载中</p><p>字　数：32 万字</p><p>更　新：2026-01-01</p></div>
<div id="intro">星海旅人是一本以校园为题材的轻小说。故事从一个平凡的下午开始。</div>
<div><a href="/novel/0/1/index.htm">目录</a></div></body></html>"""

CATALOG_HTML = """<html><head><meta http-equiv="Content-Type" content="text/html; charset=gbk"></head><body>
<div id="content"><table class="css" width="100%">
<tr><td class="vcss" colspan="4">第一卷 序章</td></tr>
<tr><td class="ccss"><a href="2.htm">第 1 章 初遇</a></td><td class="ccss2">-</td></tr>
<tr><td class="ccss"><a href="3.htm">第 2 章 旧梦</a></td><td class="ccss2">-</td></tr>
<tr><td class="ccss"><a href="4.htm">第 3 章 雨夜</a></td><td class="ccss2">-</td></tr>
</table></div></body></html>"""

CHAPTER_HTML = """<html><head><meta http-equiv="Content-Type" content="text/html; charset=gbk"></head><body>
<div id="title">星海旅人_{title}</div>
<div id="content">
<p>雨停的时候，天台上还积着一层薄薄的水。远处的城市像被人用湿布擦过一遍，灯光散成一片模糊的暖色。</p>
<p>他把伞合上，靠在栏杆边，听见楼下有人在喊谁的名字。声音被风带到高处，只剩下断断续续的几个音节。</p>
<p>「你果然在这里。」她走过来，把一本书放在他手边，封面上还留着一层细密的水珠。</p>
<p>「这本书，我找了很久。」她说，「最后一个读过它的人，把它留在了三年前的那个夏天。」</p>
<p>他没有立刻去碰那本书。风穿过楼宇之间的缝隙，带着凉意，也带着一种说不清的、久违的熟悉感。</p>
</div></body></html>"""

INDEX_HTML = """<html><head><meta http-equiv="Content-Type" content="text/html; charset=gbk"><title>轻小说文库</title></head>
<body><div class="main m_top">你好，<b>{user}</b>，欢迎回来！[<a href="/logout.php">退出</a>] [<a href="/userdetail.php">个人资料</a>]
[<a href="/bookshelf.php">我的书架</a>]</div>
<div class="nav"><a href="/modules/article/articlelist.php?class=0">全部</a>
<a href="/modules/article/articlelist.php?class=1">校园</a>
<a href="/modules/article/articlelist.php?class=2">恋爱</a></div>
</body></html>"""


BOOKS = [
    (1, "星海旅人", "铃原千夏", "连载中"),
    (2, "星海回响", "白石遥", "已完结"),
    (3, "雨中的信", "铃原千夏", "连载中"),
    (4, "恋爱寄生虫", "三秋缒", "已完结"),
    (5, "我想成为你的眼泪", "四季大雅", "已完结"),
    (6, "Star Voyager", "Alice", "连载中"),
    (7, "Starlight", "Alice", "已完结"),
]


def search_html(rows):
    body = "".join(
        '<tr><td class="odd"><a href="/book/%d.htm">%s</a>&nbsp;&nbsp;作者：%s&nbsp;&nbsp;状态：%s</td></tr>'
        % (aid, title, author, state) for aid, title, author, state in rows)
    return ('<html><head><meta http-equiv="Content-Type" content="text/html; charset=gbk">'
            '<title>搜索 - 轻小说文库</title></head>'
            '<body><div class="main m_top"><a href="/index.php">首页</a></div>'
            '<div id="content"><table class="grid" width="100%">' + body + '</table></div></body></html>')


def qval(query, name):
    """按站点的方式解查询串：原始字节先当 GBK 解（页面就是 GBK），解不动再当 UTF-8。"""
    for part in query.split("&"):
        if part.startswith(name + "="):
            raw = urllib.parse.unquote_to_bytes(part[len(name) + 1:])
            for cs in ("gbk", "utf-8"):
                try:
                    return raw.decode(cs)
                except Exception:
                    pass
            return raw.decode("utf-8", "replace")
    return ""


def run_search(query):
    key = qval(query, "searchkey").strip()
    typ = qval(query, "searchtype").strip() or "articlename"
    log("  -> search type=%s key=%r" % (typ, key))
    if not key:
        return NO_HIT_HTML
    idx = 2 if typ == "author" else 1
    rows = [b for b in BOOKS if key in b[idx]]
    return search_html(rows) if rows else NO_HIT_HTML

NO_HIT_HTML = """<html><head><meta http-equiv="Content-Type" content="text/html; charset=gbk"></head>
<body><div id="content"><b>没有找到相关书籍</b></div></body></html>"""

class H(http.server.BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *a):
        pass

    # ---------- helpers ----------
    def sid(self):
        raw = self.headers.get("Cookie") or ""
        m = re.search(r"PHPSESSID=([A-Za-z0-9]+)", raw)
        return m.group(1) if m else None

    def ensure_session(self, body):
        sid = self.sid()
        headers = []
        if sid is None or sid not in SESS:
            sid = "".join(random.choice(string.ascii_lowercase + string.digits) for _ in range(26))
            with LOCK:
                SESS[sid] = {}
            headers.append(("Set-Cookie", "PHPSESSID=%s; path=/" % sid))
        self._headers = headers
        return sid

    def send(self, code, body, ctype="text/html; charset=gbk"):
        if isinstance(body, str):
            body = body.encode("gbk", "replace")
        self.send_response(code)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        for k, v in getattr(self, "_headers", []):
            self.send_header(k, v)
        self.end_headers()
        self.wfile.write(body)

    # ---------- routes ----------
    def do_GET(self):
        p = urllib.parse.urlparse(self.path)
        path = p.path
        log("GET %s cookie=%s ua=%s" % (self.path, (self.headers.get("Cookie") or "-")[:80],
                                        (self.headers.get("User-Agent") or "-")[:40]))
        if path == "/login.php":
            sid = self.ensure_session(None)
            log("  -> login page, sid=%s" % sid)
            return self.send(200, LOGIN_HTML.format(err="", user=""))
        if path == "/checkcode.php":
            q = urllib.parse.parse_qs(p.query)
            if STALE and "rand" not in q:
                # 模拟 CDN 把 /checkcode.php 缓存了：返回的是别人那次生成的图，和图对应的会话早已不是当前会话
                if not SHARED:
                    sid0 = "shared" + str(random.randint(100000, 999999))
                    c0 = new_code()
                    with LOCK:
                        SESS[sid0] = {"code": c0}
                        SHARED["sid"] = sid0
                        SHARED["code"] = c0
                        SHARED["png"] = code_png(c0)
                with open(CODE_FILE, "w", encoding="utf-8") as f:
                    f.write(SHARED["code"] + "\n" + SHARED["sid"] + "\n")
                log("  -> checkcode SERVED FROM CACHE code=%s (belongs to sid=%s)" % (SHARED["code"], SHARED["sid"]))
                return self.send(200, SHARED["png"], "image/png")
            sid = self.ensure_session(None)
            code = new_code()
            with LOCK:
                SESS.setdefault(sid, {})["code"] = code
            with open(CODE_FILE, "w", encoding="utf-8") as f:
                f.write(code + "\n" + sid + "\n")
            log("  -> checkcode for sid=%s code=%s" % (sid, code))
            return self.send(200, code_png(code), "image/png")
        if path == "/index.php":
            ck = self.headers.get("Cookie") or ""
            m = re.search(r"jieqiUserName=([^;]+)", ck)
            return self.send(200, INDEX_HTML.format(user=urllib.parse.unquote(m.group(1)) if m else "访客"))
        if path == "/modules/article/search.php":
            # 测试用：带 WebView 标记 UA 且 key=zzz 时确有结果（模拟「普通请求被反爬挡、浏览器内核能拿到」）
            ua = self.headers.get("User-Agent") or ""
            q = p.query or ""
            if self.headers.get("Sec-Fetch-Dest") and "yyy" in q:
                return self.send(200, search_html(BOOKS))
            if "login" in (p.query or ""):
                return self.send(200, LOGIN_HTML.format(err="", user=""))
            return self.send(200, run_search(p.query))
        if path == "/modules/article/articlelist.php":
            return self.send(200, "<html><body><table><tr><td class=odd>"
                                  "<a href='/book/1.htm'>星海旅人</a>作者 ：铃原千夏</td></tr></table></body></html>")
        if path == "/":
            return self.send(200, INDEX_HTML.format(user="访客"))
        m = re.match(r"^/book/(\d+)\.htm$", path)
        if m:
            return self.send(200, BOOK_HTML)
        m = re.match(r"^/novel/\d+/(\d+)/index\.htm$", path)
        if m:
            return self.send(200, CATALOG_HTML)
        m = re.match(r"^/novel/\d+/\d+/(\d+)\.htm$", path)
        if m:
            return self.send(200, CHAPTER_HTML.format(title="第 %s 章" % m.group(1)))
        if path == "/__codes":
            return self.send(200, json.dumps(SESS), "application/json")
        return self.send(404, "<html><body>404</body></html>")

    def do_POST(self):
        p = urllib.parse.urlparse(self.path)
        n = int(self.headers.get("Content-Length") or 0)
        raw = self.rfile.read(n)
        form = urllib.parse.parse_qs(raw.decode("gbk", "replace"))
        form = {k: v[0] for k, v in form.items()}
        sid = self.sid()
        log("POST %s cookie=%s form=%s" % (self.path, (self.headers.get("Cookie") or "-")[:80],
                                           {k: v for k, v in form.items() if k != "password"}))
        if p.path == "/modules/article/search.php":
            return self.send(200, run_search(raw.decode("latin-1")))
        if p.path != "/login.php":
            return self.send(404, "<html><body>404</body></html>")
        if p.query != "do=submit":
            # jieqi：没有 do=submit 就不进登录逻辑，只把表单再渲染一遍
            log("  -> POST without do=submit: not a submit endpoint")
            self.ensure_session(None)
            return self.send(200, LOGIN_HTML.format(err="", user=form.get("username", "")))
        self.ensure_session(None)
        if sid is None or sid not in SESS:
            log("  -> no session for POST")
            return self.send(200, LOGIN_HTML.format(user=form.get("username", ""),
                                                    err='<div class="err">会话已失效，请重新输入校验码。</div>'))
        code = (form.get("checkcode") or "").strip().lower()
        expect = (SESS[sid].get("code") or "").strip().lower()
        log("  -> checkcode got=%r expect=%r sid=%s" % (code, expect, sid))
        if not code:
            return self.send(200, LOGIN_HTML.format(user=form.get("username", ""),
                                                    err='<div class="err">校验码不能为空。</div>'))
        if code != expect:
            return self.send(200, LOGIN_HTML.format(user=form.get("username", ""),
                                                    err='<div class="err">校验码错误，请重新输入。</div>'))
        if (form.get("username") or "").strip() != USER or form.get("password") != PASS:
            with LOCK:
                SESS[sid]["code"] = ""
            return self.send(200, LOGIN_HTML.format(user=form.get("username", ""),
                                                    err='<div class="err">用户名或密码错误。</div>'))
        with LOCK:
            SESS[sid]["code"] = ""
        self._headers = [("Set-Cookie", "jieqiUserInfo=jieqiUserName=%s&jieqiUserId=1; path=/" % USER),
                         ("Set-Cookie", "jieqiUserName=%s; path=/" % USER),
                         ("Location", "/index.php")]
        return self.send(302, b"")


socketserver.TCPServer.allow_reuse_address = True
if __name__ == "__main__":
    open(LOG_FILE, "w").close()
    print("mock wenku8 login on", PORT, flush=True)
    with socketserver.ThreadingTCPServer(("127.0.0.1", PORT), H) as s:
        s.serve_forever()