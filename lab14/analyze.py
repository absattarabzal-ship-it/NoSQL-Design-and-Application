import csv, sys
from datetime import datetime
from pathlib import Path
import matplotlib.pyplot as plt

def pct(vals, q):
    if not vals: return None
    idx = min(len(vals)-1, max(0, int((len(vals)-1)*q + 0.5)))
    return vals[idx]

def main():
    src = sys.argv[1] if len(sys.argv) > 1 else 'metrics.csv'
    out_dir = Path(sys.argv[2]) if len(sys.argv) > 2 else Path('charts')
    with open(src, encoding='utf-8') as f:
        rows = list(csv.DictReader(f))
    lat = sorted(float(r['latency_ms']) for r in rows if r['success'] == '1')
    errs = sum(1 for r in rows if r['success'] != '1')
    err_pct = errs / len(rows) * 100.0 if rows else 0.0
    dt = max((datetime.fromisoformat(rows[-1]['timestamp']) - datetime.fromisoformat(rows[0]['timestamp'])).total_seconds(), 1e-6)
    rps = len(rows) / dt
    print(f'{src}: n={len(rows)}, err={err_pct:.2f}%, rps={rps:.2f}, P50={pct(lat,.50)}, P95={pct(lat,.95)}, P99={pct(lat,.99)}')
    out_dir.mkdir(exist_ok=True)
    plt.figure(figsize=(8,4)); plt.plot(range(1, len(lat)+1), lat)
    plt.xlabel('Номер запроса'); plt.ylabel('Latency, мс'); plt.title('Задержка проверки номера (room_id)')
    plt.tight_layout(); plt.savefig(out_dir / 'latency.png', dpi=160); plt.close()
    plt.figure(figsize=(8,4)); plt.hist(lat, bins=15)
    plt.xlabel('Latency, мс'); plt.ylabel('Число запросов'); plt.title('Распределение задержек')
    plt.tight_layout(); plt.savefig(out_dir / 'histogram.png', dpi=160); plt.close()
    plt.figure(figsize=(6,4)); plt.bar(['Успех', 'Ошибка'], [len(rows)-errs, errs])
    plt.ylabel('Запросы'); plt.title('Результаты проверок номера')
    plt.tight_layout(); plt.savefig(out_dir / 'results.png', dpi=160); plt.close()

if __name__ == '__main__':
    main()
