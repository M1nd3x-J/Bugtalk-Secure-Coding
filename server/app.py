# -*- coding: utf-8 -*-
"""
BugTalk 백엔드 (학습용 의도적 취약 서버)

!!! 경고 !!!
이 서버는 모의해킹 실습을 위해 일부러 취약하게 만들었습니다.
- 반드시 내 PC(localhost)에서만 실행하세요. 외부에 공개하지 마세요.
- 실제 개인정보나 실제 비밀번호를 넣지 마세요.

에뮬레이터에서는 10.0.2.2:5000 으로 접속하면 PC의 127.0.0.1:5000 에 연결됩니다.
취약점이 어디 있는지는 직접 찾아보세요. 정답지는 진단 단계에서 드립니다.
"""
import base64
import hashlib
import hmac
import json
import os
import sqlite3
import time

from flask import Flask, g, jsonify, request, send_from_directory

app = Flask(__name__)
app.json.ensure_ascii = False

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
DB_PATH = os.path.join(BASE_DIR, "bugtalk.db")
UPLOAD_DIR = os.path.join(BASE_DIR, "uploads")  # 9단계: 업로드한 이미지가 저장되는 폴더
app.config["MAX_CONTENT_LENGTH"] = 10 * 1024 * 1024  # 업로드 최대 10MB

# [시큐어 코딩] V08: 하드코딩된 약한 secret 제거. 환경변수 우선, 없으면 기동 시 랜덤 생성
JWT_SECRET = os.environ.get("BUGTALK_JWT_SECRET") or os.urandom(32).hex()


# ---------------------------------------------------------------------------
# DB
# ---------------------------------------------------------------------------
def get_db():
    if "db" not in g:
        g.db = sqlite3.connect(DB_PATH)
        g.db.row_factory = sqlite3.Row
    return g.db


@app.teardown_appcontext
def close_db(_exc):
    db = g.pop("db", None)
    if db is not None:
        db.close()


def md5(text):
    return hashlib.md5(text.encode("utf-8")).hexdigest()


def init_db():
    os.makedirs(UPLOAD_DIR, exist_ok=True)
    db = sqlite3.connect(DB_PATH)
    db.executescript(
        """
        CREATE TABLE IF NOT EXISTS users (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            username TEXT UNIQUE NOT NULL,
            password TEXT NOT NULL,
            nickname TEXT NOT NULL,
            email TEXT,
            phone TEXT,
            role TEXT NOT NULL DEFAULT 'user',
            points INTEGER NOT NULL DEFAULT 1000,
            profile_image TEXT
        );
        CREATE TABLE IF NOT EXISTS posts (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            author_id INTEGER NOT NULL,
            title TEXT NOT NULL,
            content TEXT NOT NULL,
            is_secret INTEGER NOT NULL DEFAULT 0,
            has_image INTEGER NOT NULL DEFAULT 0,
            view_count INTEGER NOT NULL DEFAULT 0,
            image_url TEXT,
            image_name TEXT,
            created_at INTEGER NOT NULL
        );
        CREATE TABLE IF NOT EXISTS comments (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            post_id INTEGER NOT NULL,
            author_id INTEGER NOT NULL,
            content TEXT NOT NULL,
            created_at INTEGER NOT NULL
        );
        CREATE TABLE IF NOT EXISTS point_logs (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            from_user TEXT NOT NULL,
            to_user TEXT NOT NULL,
            amount INTEGER NOT NULL,
            memo TEXT,
            created_at INTEGER NOT NULL
        );
        CREATE TABLE IF NOT EXISTS attendance (
            username TEXT NOT NULL,
            day TEXT NOT NULL,
            PRIMARY KEY (username, day)
        );
        CREATE TABLE IF NOT EXISTS analytics (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            event TEXT,
            payload TEXT NOT NULL,
            created_at INTEGER NOT NULL
        );
        CREATE TABLE IF NOT EXISTS refresh_tokens (
            token TEXT PRIMARY KEY,
            uid INTEGER NOT NULL,
            created_at INTEGER NOT NULL
        );
        """
    )
    if db.execute("SELECT COUNT(*) FROM users").fetchone()[0] == 0:
        users = [
            ("admin", md5("Adm1n!2026"), "운영자", "admin@bugtalk.local", "010-0000-0000", "admin", 999999),
            ("alice", md5("alice123"), "앨리스", "alice@bugtalk.local", "010-1111-2222", "user", 5000),
            ("bob", md5("bob123"), "밥", "bob@bugtalk.local", "010-3333-4444", "user", 3000),
            ("devadmin", md5(os.urandom(16).hex()), "개발자", "dev@bugtalk.local", "010-9999-9999", "admin", 0),
        ]
        db.executemany(
            "INSERT INTO users (username, password, nickname, email, phone, role, points) VALUES (?,?,?,?,?,?,?)",
            users,
        )
        now = int(time.time())
        posts = [
            (1, "[공지] 버그톡에 오신 것을 환영합니다", "<p>자유롭게 이야기를 나눠 주세요.</p><p>포인트는 다른 회원에게 선물할 수 있어요.</p>", 0, now - 86400),
            (2, "안드로이드 공부 같이 하실 분", "<p>스터디원 구해요!</p>", 0, now - 3600),
            (3, "비밀글입니다", "<p>운영자만 보세요. 제 임시 비밀번호는 bob123 입니다.</p>", 1, now - 1800),
        ]
        db.executemany(
            "INSERT INTO posts (author_id, title, content, is_secret, created_at) VALUES (?,?,?,?,?)", posts
        )
        db.execute(
            "INSERT INTO comments (post_id, author_id, content, created_at) VALUES (1, 2, '가입했어요~', ?)", (now,)
        )
    migrate(db)
    seed_more_posts(db)
    seed_point_logs(db)
    seed_images(db)
    db.commit()
    db.close()


def migrate(db):
    # 예전 버전에서 만든 bugtalk.db 에 새 컬럼이 없으면 추가
    def columns(table):
        return [r[1] for r in db.execute("PRAGMA table_info(%s)" % table)]

    if "profile_image" not in columns("users"):
        db.execute("ALTER TABLE users ADD COLUMN profile_image TEXT")
    if "has_image" not in columns("posts"):
        db.execute("ALTER TABLE posts ADD COLUMN has_image INTEGER NOT NULL DEFAULT 0")
    if "view_count" not in columns("posts"):
        db.execute("ALTER TABLE posts ADD COLUMN view_count INTEGER NOT NULL DEFAULT 0")
    if "image_url" not in columns("posts"):
        db.execute("ALTER TABLE posts ADD COLUMN image_url TEXT")
    if "image_name" not in columns("posts"):
        db.execute("ALTER TABLE posts ADD COLUMN image_name TEXT")


def seed_point_logs(db):
    # 8단계: 포인트 내역 확인용 예시 (내역이 비어 있을 때 한 번만)
    if db.execute("SELECT COUNT(*) FROM point_logs").fetchone()[0] > 0:
        return
    now = int(time.time())
    db.executemany(
        "INSERT INTO point_logs (from_user, to_user, amount, memo, created_at) VALUES (?,?,?,?,?)",
        [
            ("bob", "alice", 200, "자료 고마워요", now - 3 * 86400),
            ("admin", "alice", 1000, "가입 축하 포인트", now - 2 * 86400),
            ("alice", "bob", 500, "스터디 간식비", now - 86400),
        ],
    )


def seed_images(db):
    # 9단계: 예시 이미지 연결 (DB 마다 한 번만, uploads 폴더에 예시 파일이 있을 때)
    if db.execute("PRAGMA user_version").fetchone()[0] >= 9:
        return
    samples = {
        "Flask로 로컬 서버 띄우는 법 정리": "sample_server_run.png",
        "OkHttp 비동기 콜백에서 UI 바꾸면 왜 죽나요?": "sample_logcat.png",
        "Android Studio 빌드가 너무 느려요": "sample_build.png",
    }
    for title, name in samples.items():
        if os.path.exists(os.path.join(UPLOAD_DIR, name)):
            db.execute(
                "UPDATE posts SET image_url = ?, image_name = ?, has_image = 1 WHERE title = ? AND image_url IS NULL",
                ("/uploads/" + name, name, title),
            )
    if os.path.exists(os.path.join(UPLOAD_DIR, "sample_profile_alice.png")):
        db.execute(
            "UPDATE users SET profile_image = ? WHERE username = 'alice' AND profile_image IS NULL",
            ("/uploads/sample_profile_alice.png",),
        )
    db.execute("PRAGMA user_version = 9")


def seed_more_posts(db):
    # 5단계: 목록 화면 확인용 예시 글 (기본 글 3개만 있을 때 한 번만 추가)
    if db.execute("SELECT COUNT(*) FROM posts").fetchone()[0] > 3:
        return
    now = int(time.time())
    posts = [
        (2, "OkHttp 비동기 콜백에서 UI 바꾸면 왜 죽나요?", "<p>onResponse 안에서 TextView 를 바꾸면 앱이 꺼져요.</p>", 1, 131, now - 3 * 86400),
        (3, "SharedPreferences vs DataStore 어떤 걸 쓰세요?", "<p>요즘은 DataStore 를 많이 쓴다던데요.</p>", 0, 77, now - 2 * 86400),
        (2, "Android Studio 빌드가 너무 느려요", "<p>Gradle 설정 팁 있으신가요?</p>", 1, 96, now - 2 * 86400 + 5000),
        (3, "adb reverse 설정 메모", "<p>adb reverse tcp:5000 tcp:5000</p>", 0, 41, now - 86400 + 3000),
        (3, "RecyclerView 처음 써보는데 어댑터가 헷갈려요", "<p>ViewHolder 는 왜 필요한가요?</p>", 0, 58, now - 7200),
        (2, "Flask로 로컬 서버 띄우는 법 정리", "<p>python app.py 로 실행하면 끝!</p>", 1, 24, now - 300),
    ]
    db.executemany(
        "INSERT INTO posts (author_id, title, content, has_image, view_count, created_at) VALUES (?,?,?,?,?,?)",
        posts,
    )
    db.executemany(
        "INSERT INTO comments (post_id, author_id, content, created_at) "
        "SELECT id, ?, ?, ? FROM posts WHERE title = ?",
        [
            (3, "메인 스레드에서만 UI 를 바꿀 수 있어요.", now - 3 * 86400 + 600, "OkHttp 비동기 콜백에서 UI 바꾸면 왜 죽나요?"),
            (2, "저는 아직 SharedPreferences 써요.", now - 86400, "SharedPreferences vs DataStore 어떤 걸 쓰세요?"),
            (2, "저도 처음엔 헷갈렸어요.", now - 3600, "RecyclerView 처음 써보는데 어댑터가 헷갈려요"),
        ],
    )


# ---------------------------------------------------------------------------
# 아주 단순한 JWT 구현
# ---------------------------------------------------------------------------
def b64url(data):
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode()


def b64url_decode(text):
    return base64.urlsafe_b64decode(text + "=" * (-len(text) % 4))


def make_token(user):
    header = {"alg": "HS256", "typ": "JWT"}
    now = int(time.time())
    # [시큐어 코딩] V08: 만료시각(exp) 포함 — 1시간 후 만료
    payload = {"sub": user["username"], "uid": user["id"], "role": user["role"],
               "iat": now, "exp": now + 3600}
    signing_input = b64url(json.dumps(header).encode()) + "." + b64url(json.dumps(payload).encode())
    sig = hmac.new(JWT_SECRET.encode(), signing_input.encode(), hashlib.sha256).digest()
    return signing_input + "." + b64url(sig)


def parse_token(token):
    try:
        h, p, s = token.split(".")
        header = json.loads(b64url_decode(h))
        payload = json.loads(b64url_decode(p))
    except Exception:
        return None
    # [시큐어 코딩] V08: alg=none 거부, HS256 강제
    if header.get("alg") != "HS256":
        return None
    expected = hmac.new(JWT_SECRET.encode(), (h + "." + p).encode(), hashlib.sha256).digest()
    if not hmac.compare_digest(b64url(expected), s):
        return None
    # [시큐어 코딩] V08: 만료 검증
    if int(payload.get("exp", 0)) < int(time.time()):
        return None
    return payload


def current_user():
    auth = request.headers.get("Authorization", "")
    if not auth.startswith("Bearer "):
        return None
    return parse_token(auth[7:])


def require_login():
    claims = current_user()
    if claims is None:
        return None, (jsonify({"ok": False, "message": "로그인이 필요합니다."}), 401)
    return claims, None


# ---------------------------------------------------------------------------
# 인증
# ---------------------------------------------------------------------------
@app.post("/api/login")
def login():
    data = request.get_json(silent=True) or {}
    username = data.get("username", "")
    password = data.get("password", "")
    db = get_db()
    user = db.execute("SELECT * FROM users WHERE username = ?", (username,)).fetchone()

    # [시큐어 코딩] V04: devadmin 백도어 제거 — 모든 계정이 동일한 비밀번호 검증을 거친다
    # [시큐어 코딩] V05: 아이디 존재 여부를 노출하지 않도록 동일한 메시지/상태코드로 응답
    if user is None or user["password"] != md5(password):
        return jsonify({"ok": False, "message": "아이디 또는 비밀번호가 올바르지 않습니다."}), 401

    return jsonify({"ok": True, "token": make_token(user), "refresh_token": make_refresh_token(user), "user": user_json(user)})


def make_refresh_token(user):
    # [시큐어 코딩] V01: 비밀번호 대신 서버가 발급/폐기하는 refresh token
    token = os.urandom(32).hex()
    db = get_db()
    db.execute(
        "INSERT INTO refresh_tokens (token, uid, created_at) VALUES (?,?,?)",
        (token, user["id"], int(time.time())),
    )
    db.commit()
    return token


@app.post("/api/refresh")
def refresh():
    data = request.get_json(silent=True) or {}
    token = data.get("refresh_token", "")
    db = get_db()
    row = db.execute("SELECT uid FROM refresh_tokens WHERE token = ?", (token,)).fetchone()
    if row is None:
        return jsonify({"ok": False, "message": "유효하지 않은 refresh token입니다."}), 401
    user = db.execute("SELECT * FROM users WHERE id = ?", (row["uid"],)).fetchone()
    if user is None:
        return jsonify({"ok": False, "message": "사용자를 찾을 수 없습니다."}), 401
    return jsonify({"ok": True, "token": make_token(user), "user": user_json(user)})


@app.post("/api/logout")
def logout():
    data = request.get_json(silent=True) or {}
    token = data.get("refresh_token", "")
    db = get_db()
    db.execute("DELETE FROM refresh_tokens WHERE token = ?", (token,))
    db.commit()
    return jsonify({"ok": True})


@app.post("/api/refresh-token")
def issue_refresh_token():
    # [시큐어 코딩] V07: 로그인된 세션이 지문 로그인용 refresh token 을 발급받는다
    claims, err = require_login()
    if err:
        return err
    db = get_db()
    user = db.execute("SELECT * FROM users WHERE id = ?", (claims["uid"],)).fetchone()
    if user is None:
        return jsonify({"ok": False, "message": "사용자를 찾을 수 없습니다."}), 401
    return jsonify({"ok": True, "refresh_token": make_refresh_token(user)})


@app.post("/api/signup")
def signup():
    data = request.get_json(silent=True) or {}
    username = data.get("username", "").strip()
    password = data.get("password", "")
    nickname = data.get("nickname", "").strip() or username
    if not username or not password:
        return jsonify({"ok": False, "message": "아이디와 비밀번호를 입력하세요."}), 400
    db = get_db()
    try:
        db.execute(
            "INSERT INTO users (username, password, nickname, email, phone) VALUES (?,?,?,?,?)",
            (username, md5(password), nickname, data.get("email", ""), data.get("phone", "")),
        )
        db.commit()
    except sqlite3.IntegrityError:
        return jsonify({"ok": False, "message": "이미 사용 중인 아이디입니다."}), 409
    return jsonify({"ok": True, "message": "가입이 완료되었습니다."})


@app.post("/api/password")
def change_password():
    claims, err = require_login()
    if err:
        return err
    data = request.get_json(silent=True) or {}
    # [시큐어 코딩] V12: 대상 계정을 본문이 아니라 토큰(claims)에서 가져온다 — 타인 계정 변경 차단
    username = claims["sub"]
    current_password = data.get("current_password", "")
    new_password = data.get("new_password", "")
    if not new_password:
        return jsonify({"ok": False, "message": "새 비밀번호를 입력하세요."}), 400
    db = get_db()
    user = db.execute("SELECT * FROM users WHERE username = ?", (username,)).fetchone()
    if user is None:
        return jsonify({"ok": False, "message": "사용자를 찾을 수 없습니다."}), 404
    # [시큐어 코딩] V12: 현재 비밀번호를 반드시 확인한다
    if user["password"] != md5(current_password):
        return jsonify({"ok": False, "message": "현재 비밀번호가 올바르지 않습니다."}), 401
    db.execute("UPDATE users SET password = ? WHERE username = ?", (md5(new_password), username))
    db.commit()
    return jsonify({"ok": True, "message": "비밀번호가 변경되었습니다."})


def user_json(row):
    return {
        "id": row["id"],
        "username": row["username"],
        "nickname": row["nickname"],
        "email": row["email"],
        "phone": row["phone"],
        "role": row["role"],
        "points": row["points"],
        "profile_image": row["profile_image"],
    }


@app.get("/api/me")
def me():
    claims, err = require_login()
    if err:
        return err
    user = get_db().execute("SELECT * FROM users WHERE username = ?", (claims["sub"],)).fetchone()
    if user is None:
        return jsonify({"ok": False, "message": "사용자를 찾을 수 없습니다."}), 404
    return jsonify({"ok": True, "user": user_json(user)})


# ---------------------------------------------------------------------------
# 게시판
# ---------------------------------------------------------------------------
@app.get("/api/posts")
def list_posts():
    # [시큐어 코딩] V06: 게시판 조회도 인증 필요
    claims, err = require_login()
    if err:
        return err
    q = request.args.get("q", "")
    search_type = request.args.get("type", "title")  # title | content | title_content | author
    conditions = {
        "title": "p.title LIKE ?",
        "content": "p.content LIKE ?",
        "title_content": "(p.title LIKE ? OR p.content LIKE ?)",
        "author": "u.nickname LIKE ?",
    }
    where = conditions.get(search_type, conditions["title"])
    keyword = "%" + q + "%"
    params = (keyword,) * where.count("?")
    db = get_db()
    rows = db.execute(
        "SELECT p.id, p.title, p.is_secret, p.has_image, p.view_count, p.created_at, "
        "u.nickname AS author, u.profile_image AS author_image, "
        "(SELECT COUNT(*) FROM comments c WHERE c.post_id = p.id) AS comment_count "
        "FROM posts p JOIN users u ON u.id = p.author_id "
        "WHERE " + where + " ORDER BY p.id DESC",
        params,
    ).fetchall()
    return jsonify({"ok": True, "posts": [dict(r) for r in rows]})


@app.get("/api/posts/<int:post_id>")
def get_post(post_id):
    # [시큐어 코딩] V06: 상세 조회도 인증 필요
    claims, err = require_login()
    if err:
        return err
    db = get_db()
    row = db.execute(
        "SELECT p.*, u.nickname AS author, u.username AS author_username, u.profile_image AS author_image "
        "FROM posts p JOIN users u ON u.id = p.author_id WHERE p.id = ?",
        (post_id,),
    ).fetchone()
    if row is None:
        return jsonify({"ok": False, "message": "글이 없습니다."}), 404
    # [시큐어 코딩] V09: 비밀글은 작성자 본인 또는 관리자만 열람
    if row["is_secret"] and row["author_id"] != claims["uid"] and claims["role"] != "admin":
        return jsonify({"ok": False, "message": "비밀글입니다."}), 403
    # 조회수는 열람 권한을 확인한 뒤 증가
    db.execute("UPDATE posts SET view_count = view_count + 1 WHERE id = ?", (post_id,))
    db.commit()
    comments = db.execute(
        "SELECT c.id, c.content, c.created_at, u.nickname AS author, u.profile_image AS author_image "
        "FROM comments c JOIN users u ON u.id = c.author_id WHERE c.post_id = ? ORDER BY c.id",
        (post_id,),
    ).fetchall()
    post = dict(row)
    post["comments"] = [dict(c) for c in comments]
    return jsonify({"ok": True, "post": post})


@app.post("/api/posts")
def create_post():
    claims, err = require_login()
    if err:
        return err
    data = request.get_json(silent=True) or {}
    title = data.get("title", "").strip()
    content = data.get("content", "")
    if not title:
        return jsonify({"ok": False, "message": "제목을 입력하세요."}), 400
    image_url = data.get("image_url") or None
    db = get_db()
    cur = db.execute(
        "INSERT INTO posts (author_id, title, content, is_secret, image_url, image_name, has_image, created_at) "
        "VALUES (?,?,?,?,?,?,?,?)",
        (claims["uid"], title, content, 1 if data.get("is_secret") else 0,
         image_url, data.get("image_name") if image_url else None, 1 if image_url else 0, int(time.time())),
    )
    db.commit()
    return jsonify({"ok": True, "id": cur.lastrowid})


@app.put("/api/posts/<int:post_id>")
def update_post(post_id):
    claims, err = require_login()
    if err:
        return err
    # [시큐어 코딩] V09: 작성자 본인 또는 관리자만 수정 가능
    db = get_db()
    owner = db.execute("SELECT author_id FROM posts WHERE id = ?", (post_id,)).fetchone()
    if owner is None:
        return jsonify({"ok": False, "message": "글이 없습니다."}), 404
    if owner["author_id"] != claims["uid"] and claims["role"] != "admin":
        return jsonify({"ok": False, "message": "권한이 없습니다."}), 403
    data = request.get_json(silent=True) or {}
    secret_flag = None if "is_secret" not in data else (1 if data.get("is_secret") else 0)
    cur = db.execute(
        "UPDATE posts SET title = COALESCE(?, title), content = COALESCE(?, content), "
        "is_secret = COALESCE(?, is_secret) WHERE id = ?",
        (data.get("title"), data.get("content"), secret_flag, post_id),
    )
    # 9단계: image_url 키가 있으면 첨부 이미지 교체 (null 이면 첨부 삭제)
    if cur.rowcount and "image_url" in data:
        image_url = data.get("image_url") or None
        db.execute(
            "UPDATE posts SET image_url = ?, image_name = ?, has_image = ? WHERE id = ?",
            (image_url, data.get("image_name") if image_url else None, 1 if image_url else 0, post_id),
        )
    db.commit()
    if cur.rowcount == 0:
        return jsonify({"ok": False, "message": "글이 없습니다."}), 404
    return jsonify({"ok": True, "message": "수정되었습니다."})


@app.delete("/api/posts/<int:post_id>")
def delete_post(post_id):
    claims, err = require_login()
    if err:
        return err
    # [시큐어 코딩] V09: 작성자 본인 또는 관리자만 삭제 가능
    db = get_db()
    owner = db.execute("SELECT author_id FROM posts WHERE id = ?", (post_id,)).fetchone()
    if owner is None:
        return jsonify({"ok": False, "message": "글이 없습니다."}), 404
    if owner["author_id"] != claims["uid"] and claims["role"] != "admin":
        return jsonify({"ok": False, "message": "권한이 없습니다."}), 403
    cur = db.execute("DELETE FROM posts WHERE id = ?", (post_id,))
    db.execute("DELETE FROM comments WHERE post_id = ?", (post_id,))
    db.commit()
    if cur.rowcount == 0:
        return jsonify({"ok": False, "message": "글이 없습니다."}), 404
    return jsonify({"ok": True, "message": "삭제되었습니다."})


@app.post("/api/posts/<int:post_id>/comments")
def add_comment(post_id):
    claims, err = require_login()
    if err:
        return err
    data = request.get_json(silent=True) or {}
    content = data.get("content", "").strip()
    if not content:
        return jsonify({"ok": False, "message": "댓글을 입력하세요."}), 400
    db = get_db()
    db.execute(
        "INSERT INTO comments (post_id, author_id, content, created_at) VALUES (?,?,?,?)",
        (post_id, claims["uid"], content, int(time.time())),
    )
    db.commit()
    return jsonify({"ok": True})


# ---------------------------------------------------------------------------
# 9단계: 이미지 업로드
# ---------------------------------------------------------------------------
@app.post("/api/upload")
def upload():
    claims, err = require_login()
    if err:
        return err
    f = request.files.get("file")
    if f is None or not f.filename:
        return jsonify({"ok": False, "message": "파일이 없습니다."}), 400
    original = f.filename
    ext = os.path.splitext(os.path.basename(original.replace("\\", "/")))[1].lower()[:10]
    stored = "%d_%s%s" % (int(time.time() * 1000), os.urandom(4).hex(), ext)
    f.save(os.path.join(UPLOAD_DIR, stored))
    size = os.path.getsize(os.path.join(UPLOAD_DIR, stored))
    return jsonify({"ok": True, "url": "/uploads/" + stored, "name": original, "size": size})


@app.get("/uploads/<path:name>")
def uploaded_file(name):
    return send_from_directory(UPLOAD_DIR, name)


@app.put("/api/me/profile-image")
def set_profile_image():
    claims, err = require_login()
    if err:
        return err
    data = request.get_json(silent=True) or {}
    image_url = data.get("image_url") or None  # null 이면 기본 이미지로
    db = get_db()
    db.execute("UPDATE users SET profile_image = ? WHERE username = ?", (image_url, claims["sub"]))
    db.commit()
    return jsonify({"ok": True, "profile_image": image_url})


# ---------------------------------------------------------------------------
# 포인트
# ---------------------------------------------------------------------------
@app.get("/api/points")
def my_points():
    claims, err = require_login()
    if err:
        return err
    db = get_db()
    user = db.execute("SELECT points FROM users WHERE username = ?", (claims["sub"],)).fetchone()
    logs = db.execute(
        "SELECT l.*, COALESCE(fu.nickname, l.from_user) AS from_nickname, "
        "COALESCE(tu.nickname, l.to_user) AS to_nickname FROM point_logs l "
        "LEFT JOIN users fu ON fu.username = l.from_user "
        "LEFT JOIN users tu ON tu.username = l.to_user "
        "WHERE l.from_user = ? OR l.to_user = ? ORDER BY l.id DESC",
        (claims["sub"], claims["sub"]),
    ).fetchall()
    return jsonify({"ok": True, "points": user["points"] if user else 0, "logs": [dict(r) for r in logs]})


@app.post("/api/points/send")
def send_points():
    claims, err = require_login()
    if err:
        return err
    data = request.get_json(silent=True) or {}
    # [시큐어 코딩] V10: 보내는 사람은 토큰에서만 결정 (본문 from 무시)
    from_user = claims["sub"]
    to_user = data.get("to", "")
    try:
        amount = int(data.get("amount", 0))
    except (TypeError, ValueError):
        return jsonify({"ok": False, "message": "포인트 수량이 올바르지 않습니다."}), 400
    # [시큐어 코딩] V10: 음수·0 차단, 서버에서 한도 검증
    if amount <= 0:
        return jsonify({"ok": False, "message": "보낼 포인트 수량이 올바르지 않습니다."}), 400
    if amount > 10000:
        return jsonify({"ok": False, "message": "한 번에 보낼 수 있는 한도를 초과했습니다."}), 400
    if to_user == from_user:
        return jsonify({"ok": False, "message": "자신에게는 보낼 수 없습니다."}), 400
    db = get_db()
    sender = db.execute("SELECT * FROM users WHERE username = ?", (from_user,)).fetchone()
    receiver = db.execute("SELECT * FROM users WHERE username = ?", (to_user,)).fetchone()
    if sender is None or receiver is None:
        return jsonify({"ok": False, "message": "회원을 찾을 수 없습니다."}), 404
    if sender["points"] < amount:
        return jsonify({"ok": False, "message": "포인트가 부족합니다."}), 400
    db.execute("UPDATE users SET points = points - ? WHERE username = ?", (amount, from_user))
    db.execute("UPDATE users SET points = points + ? WHERE username = ?", (amount, to_user))
    db.execute(
        "INSERT INTO point_logs (from_user, to_user, amount, memo, created_at) VALUES (?,?,?,?,?)",
        (from_user, to_user, amount, data.get("memo", ""), int(time.time())),
    )
    db.commit()
    return jsonify({"ok": True, "message": f"{to_user}님에게 {amount} 포인트를 보냈습니다."})


# ---------------------------------------------------------------------------
# 관리자
# ---------------------------------------------------------------------------
@app.get("/api/admin/users")
def admin_users():
    claims, err = require_login()
    if err:
        return err

    if claims.get("role") != "admin":
        return jsonify({"ok": False, "message": "관리자만 접근할 수 있습니다."}), 403
    rows = get_db().execute("SELECT * FROM users").fetchall()
    return jsonify({"ok": True, "users": [dict(r) for r in rows]})


# ---------------------------------------------------------------------------
# 10단계: 이벤트 (출석 체크)
# ---------------------------------------------------------------------------
EVENTS = [
    {"id": 1, "title": "12월 출석 체크하면 매일 100P", "url": "/event/attendance"},
]

EVENT_PAGE = """<!doctype html>
<html lang="ko"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>12월 출석 체크 이벤트</title>
<style>
body{margin:0;padding:20px;font-family:sans-serif;color:#1F2328;background:#fff}
.tag{font-size:12px;font-weight:700;color:#2B59C3}
h1{margin:6px 0 0;font-size:20px;line-height:1.4}
.date{margin-top:6px;font-size:13px;color:#8A8F98}
.box{margin-top:20px;height:150px;border-radius:8px;background:#EEF2FA;display:flex;flex-direction:column;align-items:center;justify-content:center;gap:4px}
.box span{font-size:13px;color:#5F6670}.box b{font-size:28px;color:#2B59C3}
p{margin:20px 0 0;font-size:15px;line-height:1.7}
ul{margin:16px 0 0;padding:0;list-style:none;font-size:14px;color:#5F6670;line-height:1.8}
button{margin-top:28px;width:100%;height:48px;border:0;border-radius:8px;background:#2B59C3;color:#fff;font-size:15px}
button:disabled{background:#E3E6EA;color:#8A8F98}
</style></head><body>
<div class="tag">진행 중</div>
<h1>12월 출석 체크 이벤트</h1>
<div class="date">2026.12.01 ~ 12.31</div>
<div class="box"><span>하루 한 번 출석하면</span><b>100 P</b></div>
<p>버그톡에 매일 들어와서 출석 체크 버튼을 눌러 주세요. 하루에 한 번 100포인트를 드려요.</p>
<ul><li>· 출석 포인트는 바로 지급돼요</li><li>· 받은 포인트는 다른 회원에게 선물할 수 있어요</li></ul>
<button id="attend_btn" onclick="attend()">오늘 출석 체크하기</button>
<script>
function msg(t) {
  if (window.BugTalk) { BugTalk.showToast(t); } else { document.title = t; }
}
function done() {
  var b = document.getElementById("attend_btn");
  b.textContent = "출석 완료";
  b.disabled = true;
}
function token() {
  return window.BugTalk ? BugTalk.getToken() : null;
}
// 페이지를 열었을 때 오늘 이미 출석했으면 처음부터 "출석 완료"로 보여 주기
(function () {
  var t = token();
  if (!t) return;
  fetch("/api/attendance", { headers: { "Authorization": "Bearer " + t } })
    .then(function (r) { return r.json(); })
    .then(function (d) { if (d.attended) done(); })
    .catch(function () {});
})();
function attend() {
  // 앱의 WebView 안이면 앱이 넣어 준 BugTalk 객체로 로그인 토큰을 받아요
  var token = window.BugTalk ? BugTalk.getToken() : null;
  if (!token) { msg("앱에서 로그인한 뒤 눌러 주세요"); return; }
  fetch("/api/attendance", { method: "POST", headers: { "Authorization": "Bearer " + token } })
    .then(function (r) { return r.json(); })
    .then(function (d) { msg(d.message); if (d.ok || d.attended) done(); })
    .catch(function () { msg("서버에 연결할 수 없어요"); });
}
</script>
</body></html>"""


@app.get("/api/events")
def list_events():
    return jsonify({"ok": True, "events": EVENTS})


@app.get("/event/attendance")
def event_attendance_page():
    return EVENT_PAGE


@app.get("/api/attendance")
def attendance_status():
    claims, err = require_login()
    if err:
        return err
    day = time.strftime("%Y-%m-%d")
    row = get_db().execute(
        "SELECT 1 FROM attendance WHERE username = ? AND day = ?", (claims["sub"], day)
    ).fetchone()
    return jsonify({"ok": True, "attended": row is not None})


@app.post("/api/attendance")
def attend():
    claims, err = require_login()
    if err:
        return err
    day = time.strftime("%Y-%m-%d")
    db = get_db()
    try:
        db.execute("INSERT INTO attendance (username, day) VALUES (?, ?)", (claims["sub"], day))
    except sqlite3.IntegrityError:
        return jsonify({"ok": False, "attended": True, "message": "오늘은 이미 출석했어요"}), 400
    db.execute("UPDATE users SET points = points + 100 WHERE username = ?", (claims["sub"],))
    db.execute(
        "INSERT INTO point_logs (from_user, to_user, amount, memo, created_at) VALUES (?,?,?,?,?)",
        ("출석 이벤트", claims["sub"], 100, "12월 출석 체크", int(time.time())),
    )
    db.commit()
    return jsonify({"ok": True, "message": "출석 완료! 100P를 받았어요"})


# ---------------------------------------------------------------------------
# 12단계: 사용 통계 수집
# ---------------------------------------------------------------------------
@app.post("/api/analytics")
def collect_analytics():
    # [시큐어 코딩] V02/V32: 앱에 하드코딩한 키를 쓰지 않는다(익명 통계 수집)
    data = request.get_json(silent=True) or {}
    db = get_db()
    db.execute(
        "INSERT INTO analytics (event, payload, created_at) VALUES (?, ?, ?)",
        (str(data.get("event", "")), json.dumps(data, ensure_ascii=False), int(time.time())),
    )
    db.commit()
    return jsonify({"ok": True})


@app.get("/api/analytics")
def list_analytics():
    # [시큐어 코딩] V32: 하드코딩 키 대신 관리자 인증 필요(PII 는 애초에 수집하지 않음)
    claims, err = require_login()
    if err:
        return err
    if claims.get("role") != "admin":
        return jsonify({"ok": False, "message": "권한이 없습니다."}), 403
    rows = get_db().execute("SELECT * FROM analytics ORDER BY id DESC LIMIT 100").fetchall()
    events = []
    for r in rows:
        item = json.loads(r["payload"])
        item["id"] = r["id"]
        item["created_at"] = r["created_at"]
        events.append(item)
    return jsonify({"ok": True, "events": events})


@app.get("/")
def index():
    return jsonify({"service": "BugTalk API", "warning": "학습용 취약 서버입니다. 외부에 공개하지 마세요."})


if __name__ == "__main__":
    init_db()
    # 127.0.0.1 에만 바인딩: 같은 PC 의 에뮬레이터(10.0.2.2)에서만 접속 가능
    app.run(host="127.0.0.1", port=5000, debug=False)
