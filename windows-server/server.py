import socket
import struct
import threading
import time
import io
import tkinter as tk
from tkinter import ttk, messagebox
import mss
from PIL import Image

PORT = 5909

class VirtualMonitorServerApp:
    def __init__(self, root):
        self.root = root
        self.root.title("Virtual Monitor Server (Windows -> Android)")
        self.root.geometry("460x360")
        self.root.configure(bg="#0D131F")
        self.root.resizable(False, False)

        self.running = False
        self.server_socket = None
        self.selected_monitor = tk.IntVar(value=1)
        self.quality = tk.IntVar(value=70)
        self.fps = tk.IntVar(value=30)

        self.build_ui()

    def get_local_ip(self):
        try:
            s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
            s.connect(("8.8.8.8", 80))
            ip = s.getsockname()[0]
            s.close()
            return ip
        except Exception:
            return "127.0.0.1"

    def build_ui(self):
        tk.Label(
            self.root, text="Виртуальный монитор • Сервер ПК",
            font=("Segoe UI", 15, "bold"), fg="#FFFFFF", bg="#0D131F"
        ).pack(pady=(16, 4))

        ip = self.get_local_ip()
        tk.Label(
            self.root, text=f"IP-адрес этого ПК: {ip}",
            font=("Segoe UI", 11, "bold"), fg="#38BDF8", bg="#0D131F"
        ).pack(pady=(0, 12))

        frame = tk.Frame(self.root, bg="#162032", padx=16, pady=14)
        frame.pack(fill="x", padx=20)

        with mss.mss() as sct:
            monitors = [f"Монитор {i} ({m['width']}x{m['height']})" for i, m in enumerate(sct.monitors) if i > 0]
            if not monitors:
                monitors = ["Монитор 1 (Основной)"]

        tk.Label(frame, text="Выберите экран для трансляции (режим Расширить):", fg="#E2E8F0", bg="#162032").pack(anchor="w")
        self.combo_mon = ttk.Combobox(frame, values=monitors, state="readonly")
        self.combo_mon.current(len(monitors) - 1)
        self.combo_mon.pack(fill="x", pady=(4, 10))

        tk.Label(frame, text="Качество потока (JPEG %):", fg="#E2E8F0", bg="#162032").pack(anchor="w")
        tk.Scale(frame, from_=30, to=95, orient="horizontal", variable=self.quality, bg="#162032", fg="#FFFFFF", highlightthickness=0).pack(fill="x", pady=(0, 8))

        self.status_lbl = tk.Label(
            self.root, text="Статус: Остановлен. Нажмите Запустить.",
            font=("Segoe UI", 10), fg="#94A3B8", bg="#0D131F"
        )
        self.status_lbl.pack(pady=12)

        self.btn_toggle = tk.Button(
            self.root, text="▶ Запустить трансляцию экрана",
            font=("Segoe UI", 11, "bold"), fg="#FFFFFF", bg="#1E88E5",
            activebackground="#1565C0", relief="flat", height=2,
            command=self.toggle_server
        )
        self.btn_toggle.pack(fill="x", padx=20)

    def toggle_server(self):
        if not self.running:
            self.running = True
            self.btn_toggle.config(text="■ Остановить сервер", bg="#DC2626")
            self.status_lbl.config(text=f"Ожидание подключения Galaxy S9 по порту {PORT}...", fg="#4ADE80")
            threading.Thread(target=self.run_server, daemon=True).start()
        else:
            self.running = False
            if self.server_socket:
                try:
                    self.server_socket.close()
                except Exception:
                    pass
            self.btn_toggle.config(text="▶ Запустить трансляцию экрана", bg="#1E88E5")
            self.status_lbl.config(text="Статус: Остановлен.", fg="#94A3B8")

    def run_server(self):
        self.server_socket = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        self.server_socket.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        try:
            self.server_socket.bind(("0.0.0.0", PORT))
            self.server_socket.listen(1)
        except Exception as e:
            self.root.after(0, lambda: messagebox.showerror("Ошибка", f"Не удалось открыть порт {PORT}: {e}"))
            return

        while self.running:
            try:
                client, addr = self.server_socket.accept()
                client.setsockopt(socket.IPPROTO_TCP, socket.TCP_NODELAY, 1)
                self.root.after(0, lambda: self.status_lbl.config(text=f"Подключен телефон: {addr[0]}", fg="#38BDF8"))
                self.stream_to_client(client)
            except Exception:
                break

    def stream_to_client(self, client):
        mon_idx = self.combo_mon.current() + 1
        with mss.mss() as sct:
            if mon_idx >= len(sct.monitors):
                mon_idx = 1
            monitor = sct.monitors[mon_idx]
            while self.running:
                start_t = time.time()
                try:
                    sct_img = sct.grab(monitor)
                    img = Image.frombytes("RGB", sct_img.size, sct_img.bgra, "raw", "BGRX")
                    img.thumbnail((1920, 1080), Image.Resampling.BILINEAR)
                    buf = io.BytesIO()
                    img.save(buf, format="JPEG", quality=self.quality.get())
                    data = buf.getvalue()
                    client.sendall(struct.pack(">I", len(data)) + data)
                    elapsed = time.time() - start_t
                    sleep_time = max(0.0, (1.0 / self.fps.get()) - elapsed)
                    if sleep_time > 0:
                        time.sleep(sleep_time)
                except Exception:
                    break
        try:
            client.close()
        except Exception:
            pass
        if self.running:
            self.root.after(0, lambda: self.status_lbl.config(text=f"Ожидание подключения Galaxy S9 по порту {PORT}...", fg="#4ADE80"))

if __name__ == "__main__":
    root = tk.Tk()
    app = VirtualMonitorServerApp(root)
    root.mainloop()
