import argparse, csv, os, random, time
from datetime import datetime, timezone
from pymongo import MongoClient

def main():
    p = argparse.ArgumentParser()
    p.add_argument('--records', type=int, default=600)
    p.add_argument('--reads', type=int, default=200)
    p.add_argument('--warmup', type=int, default=20)
    p.add_argument('--seed', type=int, default=14)
    p.add_argument('--out', type=str, default='metrics.csv')
    a = p.parse_args()
    uri = os.getenv('MONGO_URI', 'mongodb://localhost:27017')
    client = MongoClient(uri, serverSelectionTimeoutMS=3000)
    client.admin.command('ping')
    coll = client.lab14_monitoring.rooms
    coll.delete_many({'source': 'lab14_hotel'})
    statuses = ['available', 'occupied', 'cleaning', 'maintenance']
    docs = [
        {
            'source': 'lab14_hotel',
            'room_id': i,
            'room_number': f'{100 + i // 20}{i % 20:02d}',
            'category': 'standard' if i % 3 else 'suite',
            'status': statuses[i % len(statuses)],
        }
        for i in range(a.records)
    ]
    coll.insert_many(docs)
    rng = random.Random(a.seed)
    for _ in range(a.warmup):
        coll.find_one({'source': 'lab14_hotel', 'room_id': rng.randrange(a.records)})
    with open(a.out, 'w', newline='', encoding='utf-8') as f:
        w = csv.writer(f)
        w.writerow(['timestamp', 'latency_ms', 'success'])
        for _ in range(a.reads):
            rid = rng.randrange(a.records)
            t0 = time.perf_counter()
            ok = 1
            try:
                if coll.find_one({'source': 'lab14_hotel', 'room_id': rid}) is None:
                    ok = 0
            except Exception:
                ok = 0
            dt = (time.perf_counter() - t0) * 1000.0
            w.writerow([datetime.now(timezone.utc).isoformat(), round(dt, 3), ok])
    client.close()

if __name__ == '__main__':
    main()
