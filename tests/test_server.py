#!/usr/bin/env python3
"""yadb 服务器版自测：先启动 Server 并 adb forward，然后运行
  ADB_SERIAL=localhost:21000 python3 tests/test_server.py
只依赖标准库。
"""
import base64
import http.client
import json
import os
import subprocess
import sys

PORT = int(os.environ.get("YADB_PORT", "9008"))
_req_id = 0


def _request(method, path, body=None, headers=None):
    conn = http.client.HTTPConnection("127.0.0.1", PORT, timeout=30)
    try:
        conn.request(method, path, body=body, headers=headers or {})
        resp = conn.getresponse()
        return resp.status, resp.getheader("Content-Type", ""), resp.read()
    finally:
        conn.close()


def rpc(method, params=None):
    global _req_id
    _req_id += 1
    payload = json.dumps({"jsonrpc": "2.0", "id": _req_id, "method": method,
                          "params": params if params is not None else []}).encode()
    status, _, raw = _request("POST", "/jsonrpc/0", payload,
                              {"Content-Type": "application/json"})
    assert status == 200, status
    body = json.loads(raw.decode())
    assert body["id"] == _req_id, body
    if "error" in body:
        raise RuntimeError(body["error"])
    return body["result"]


def forward():
    serial = os.environ.get("ADB_SERIAL")
    cmd = ["adb"] + (["-s", serial] if serial else []) + ["forward", f"tcp:{PORT}", f"tcp:{PORT}"]
    subprocess.run(cmd, check=True, stdout=subprocess.DEVNULL)


def test_rpc():
    assert rpc("ping") == "pong"

    info = rpc("deviceInfo", [0])
    assert isinstance(info, dict) and info["displayWidth"] > 0 and info["displayHeight"] > 0

    displays = json.loads(rpc("getDisplays"))
    assert isinstance(displays, list) and any(d["displayId"] == 0 and d["default"] for d in displays)
    others = [d["displayId"] for d in displays if d["displayId"] != 0]

    try:
        rpc("notExistMethod")
        raise AssertionError("expected JSON-RPC error")
    except RuntimeError as e:
        assert "Method not found" in str(e)

    try:
        rpc("click", [])
        raise AssertionError("expected invalid params error")
    except RuntimeError as e:
        assert "Invalid params" in str(e)

    assert rpc("click", [100, 100, 20]) is True
    assert rpc("swipe", [100, 200, 150, 250, 50]) is True
    assert rpc("longPressDrag", [100, 200, 150, 250, 50, 50]) is True
    assert rpc("pinch", [200, 300, 200, 100, 50]) is True
    assert rpc("threeFingerSwipe", [200, 300, 200, 200, 50]) is True

    shot = base64.b64decode(rpc("takeScreenshot", [1, 80]))
    assert shot.startswith(b"\xff\xd8\xff"), shot[:4]
    path = rpc("takeScreenshot", ["yadb_test.jpg", 1, 80])
    assert path.startswith("/") and os.path.basename(path) == "yadb_test.jpg"

    xml = rpc("dumpWindowHierarchy", [])
    assert xml.startswith("<?xml") and xml.rstrip().endswith("</hierarchy>")

    if others:
        d = others[0]
        assert rpc("click", [10, 10, 20, d]) is True
        assert len(base64.b64decode(rpc("takeScreenshot", [1, 80, d]))) > 100
        assert rpc("dumpWindowHierarchy", [False, 10, False, d]).startswith("<?xml")


def test_http():
    status, _, body = _request("GET", "/ping")
    assert status == 200 and body == b"pong"

    status, ctype, body = _request("GET", "/screenshot/0")
    assert status == 200 and ctype.startswith("image/jpeg") and body.startswith(b"\xff\xd8\xff")

    status, _, _ = _request("GET", "/screenshot/999")
    assert status == 404, status


def test_viewer():
    for path in ("/", "/viewer"):
        status, ctype, body = _request("GET", path)
        html = body.decode()
        assert status == 200 and ctype.startswith("text/html"), (status, ctype)
        assert "YADB UI Viewer" in html and "dumpWindowHierarchy" in html and "/screenshot/" in html
        assert html.rstrip().endswith("</html>")


def test_keepalive():
    conn = http.client.HTTPConnection("127.0.0.1", PORT, timeout=30)
    try:
        first_sock = None
        for i in range(3):
            payload = json.dumps({"jsonrpc": "2.0", "id": i, "method": "ping", "params": []}).encode()
            conn.request("POST", "/jsonrpc/0", payload, {"Content-Type": "application/json"})
            resp = conn.getresponse()
            assert resp.getheader("Connection") == "keep-alive", resp.getheader("Connection")
            body = json.loads(resp.read().decode())
            assert body["id"] == i and body["result"] == "pong"
            if first_sock is None:
                first_sock = conn.sock
            assert conn.sock is first_sock  # 同一 TCP 连接复用
        conn.request("GET", "/ping")
        resp = conn.getresponse()
        assert resp.getheader("Connection") == "keep-alive"
        assert resp.read() == b"pong"
    finally:
        conn.close()


def test_batch():
    def from_kw(i, method, params=None):
        return {"jsonrpc": "2.0", "id": i, "method": method,
                "params": params if params is not None else []}

    batch = [
        from_kw(1, "ping"),
        from_kw(2, "deviceInfo"),
        from_kw(3, "notExistMethod"),
        from_kw(4, "click", [10, 10, 0]),
        from_kw(5, "dumpWindowHierarchy", [False, 10, False, 0]),
    ]
    payload = json.dumps(batch).encode()
    status, _, raw = _request("POST", "/jsonrpc/0", payload, {"Content-Type": "application/json"})
    assert status == 200
    responses = json.loads(raw.decode())
    assert isinstance(responses, list) and [r["id"] for r in responses] == [1, 2, 3, 4, 5]
    assert responses[0]["result"] == "pong"
    assert responses[1]["result"]["displayWidth"] > 0
    assert responses[2]["error"]["code"] == -32601
    assert responses[3]["result"] is True
    assert responses[4]["result"].startswith("<?xml")

    # 批量中参数错误不影响其他项
    batch2 = [from_kw(10, "click", []), from_kw(11, "ping")]
    status, _, raw = _request("POST", "/jsonrpc/0", json.dumps(batch2).encode(),
                              {"Content-Type": "application/json"})
    responses = json.loads(raw.decode())
    assert responses[0]["error"]["code"] == -32602 and responses[1]["result"] == "pong"


def test_stop():
    status, _, body = _request("GET", "/stop")
    assert status == 200 and body == b"Server stopped!!!"


if __name__ == "__main__":
    forward()
    for fn in (test_rpc, test_http, test_viewer, test_keepalive, test_batch):
        fn()
        print(fn.__name__, "OK")
    if "--keep" not in sys.argv:
        test_stop()
        print("test_stop OK")
    print("ALL OK")
