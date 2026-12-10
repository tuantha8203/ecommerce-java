#!/usr/bin/env bash
# P27: đo giữ hàng dưới tải đồng thời để so sánh optimistic và pessimistic locking (ADR-003).
# App phải đang chạy và ghi log vào file $LOG. Cách dùng:
#   LOG=/tmp/p27-optimistic.log ./scripts/bench-stock-locking.sh hot    [requests] [concurrency]
#   LOG=/tmp/p27-optimistic.log ./scripts/bench-stock-locking.sh spread [requests] [concurrency]
#   LOG=/tmp/p27-optimistic.log ./scripts/bench-stock-locking.sh pairs  [requests] [concurrency]
#   hot:    mọi request mua CÙNG một sản phẩm (tranh chấp cao)
#   spread: mỗi request mua ngẫu nhiên 1 trong 20 sản phẩm (tranh chấp thấp)
#   pairs:  mỗi đơn có 2 sản phẩm, đơn chẵn/lẻ đảo thứ tự (kiểm tra deadlock)
set -euo pipefail

scenario=${1:?"cần kịch bản: hot, spread hoặc pairs"}
requests=${2:-500}
concurrency=${3:-50}
base=${BASE:-http://localhost:8080}
log=${LOG:?"cần LOG=đường dẫn file log của app"}

case "$scenario" in
  hot)    products="14" ;;
  spread) products="$(seq -s ' ' 14 33)" ;;
  pairs)  products="14 15" ;;
  *) echo "kịch bản không hợp lệ: $scenario" >&2; exit 1 ;;
esac

# Đủ hàng cho mọi request: lỗi (nếu có) chỉ đến từ tranh chấp, không phải hết hàng
for id in $products; do
  curl -sf -o /dev/null -X PUT "$base/api/v1/admin/inventory/$id" \
    -H 'Content-Type: application/json' -d "{\"available\":$requests}"
done

export BASE="$base" PRODUCTS="$products" SCENARIO="$scenario" RUN="$(date +%s)"
retries_before=$(grep -c "thử lại lần" "$log" || true)
start=$(date +%s.%N)

seq 1 "$requests" | xargs -P "$concurrency" -I{} bash -c '
  i={}
  if [ "$SCENARIO" = pairs ]; then
    if (( i % 2 )); then items="{\"productId\":14,\"quantity\":1},{\"productId\":15,\"quantity\":1}"
    else                 items="{\"productId\":15,\"quantity\":1},{\"productId\":14,\"quantity\":1}"; fi
  else
    ids=($PRODUCTS); id=${ids[$(( RANDOM % ${#ids[@]} ))]}
    items="{\"productId\":$id,\"quantity\":1}"
  fi
  curl -s -o /dev/null -w "%{http_code} %{time_total}\n" -X POST "$BASE/api/v1/orders" \
    -H "Content-Type: application/json" \
    -d "{\"customerEmail\":\"bench-$RUN-$i@example.com\",\"items\":[$items]}"
' > /tmp/bench-results.txt

end=$(date +%s.%N)
retries_after=$(grep -c "thử lại lần" "$log" || true)

ok=$(grep -c '^201 ' /tmp/bench-results.txt || true)
conflict=$(grep -c '^409 ' /tmp/bench-results.txt || true)
other=$(( requests - ok - conflict ))
elapsed=$(awk -v s="$start" -v e="$end" 'BEGIN { printf "%.2f", e - s }')
throughput=$(awk -v n="$ok" -v t="$elapsed" 'BEGIN { printf "%.1f", n / t }')
latency=$(awk '{ print $2 * 1000 }' /tmp/bench-results.txt | sort -n \
  | awk '{ a[NR] = $1 } END { printf "p50=%.0fms p95=%.0fms max=%.0fms", a[int(NR*0.5)], a[int(NR*0.95)], a[NR] }')
stock=$(curl -s "$base/api/v1/admin/inventory/${products%% *}")

echo "kịch bản=$scenario requests=$requests concurrency=$concurrency"
echo "201=$ok 409=$conflict khác=$other thời_gian=${elapsed}s throughput=${throughput}đơn/s thử_lại=$(( retries_after - retries_before ))"
echo "độ_trễ: $latency"
echo "tồn_kho sản phẩm ${products%% *}: $stock"