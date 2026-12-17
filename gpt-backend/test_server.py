import os
import json
import threading
import unittest
from unittest.mock import patch
from urllib.request import Request, urlopen
from urllib.error import HTTPError
from io import BytesIO

os.environ["OPENAI_API_KEY"] = "test-only"
os.environ["UNCIV_ACCESS_TOKEN"] = "test-token"
os.environ["OPENAI_MODEL"] = "test-model"
import server

class GatewayTests(unittest.TestCase):
    def setUp(self):
        self.http = server.ThreadingHTTPServer(("127.0.0.1", 0), server.Handler)
        self.thread = threading.Thread(target=self.http.serve_forever, daemon=True)
        self.thread.start()

    def tearDown(self):
        self.http.shutdown()
        self.http.server_close()
        self.thread.join()

    def post(self, state, token="test-token"):
        req = Request("http://127.0.0.1:%s/strategy" % self.http.server_port,
                      data=json.dumps(state).encode(),
                      headers={"Authorization": "Bearer " + token, "Content-Type": "application/json"})
        try:
            with urlopen(req, timeout=3) as response:
                return response.status, json.load(response)
        except HTTPError as e:
            return e.code, json.load(e)

    def fake_response(self, value):
        return BytesIO(json.dumps({"output": [{"type": "message", "content": [{"type": "output_text", "text": value}]}]}).encode())

    def test_authentication(self):
        with patch.object(server, "urlopen") as upstream:
            self.assertEqual(self.post({}, "wrong")[0], 401)
            upstream.assert_not_called()

    def test_research(self):
        with patch.object(server, "urlopen", return_value=self.fake_response("Writing")):
            self.assertEqual(self.post({"civilization": "Greece", "cities": 2, "candidates": ["Writing"]}), (200, {"technology": "Writing"}))

    def test_invalid_research(self):
        with patch.object(server, "urlopen", return_value=self.fake_response("Invalid")):
            self.assertEqual(self.post({"civilization": "Greece", "cities": 2, "candidates": ["Writing"]})[0], 422)

    def test_chat_orders(self):
        for order, expected in [("SCIENCE", "SCIENCE"), ("JOIN_PARTNER_WARS", "JOIN_PARTNER_WARS"), ("UNKNOWN", "NONE")]:
            with patch.object(server, "urlopen", return_value=self.fake_response(json.dumps({"reply": "Compris", "order": order}))):
                self.assertEqual(self.post({"mode": "chat", "civilization": "Greece", "cities": 2, "history": ["Bonjour"]}), (200, {"reply": "Compris", "order": expected}))

if __name__ == "__main__":
    unittest.main()
