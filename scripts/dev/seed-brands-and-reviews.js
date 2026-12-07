// CHỈ DÙNG CHO DEV. Chạy lại được.
// Công thức cố định để tính trước kết quả facets:
//   brand    = BRANDS[_id % 5] cho MỌI sản phẩm
//   đánh giá  chỉ cho sản phẩm có _id % 10 == 0; với base = _id / 10:
//             số đánh giá = 1 + base % 3, điểm thứ k = 1 + (base + k) % 5
const BRANDS = ["Coolmate", "Routine", "Yody", "Owen", "Biti's"];

// Update dùng aggregation pipeline: giá trị mới tính từ chính document ($_id)
const brands = db.products.updateMany({}, [{$set: {brand: {$arrayElemAt: [BRANDS, {$toInt: {$mod: ["$_id", 5]}}]}}}]);
print("brand: khớp", brands.matchedCount, "sửa", brands.modifiedCount);

db.reviews.deleteMany({comment: "seed"});
let reviewId = 0;
const batch = [];
db.products.find({_id: {$mod: [10, 0]}}, {_id: 1}).forEach(p => {
    const base = Math.floor(Number(p._id.toString()) / 10);
    const count = 1 + base % 3;
    for (let k = 0; k < count; k++) {
        batch.push({
            _id: NumberLong(String(++reviewId)),
            productId: p._id,
            rating: NumberInt(1 + (base + k) % 5),
            comment: "seed",
            createdAt: new Date()
        });
        if (batch.length === 5000) {
            db.reviews.insertMany(batch);
            batch.length = 0;
        }
    }
});
if (batch.length) db.reviews.insertMany(batch);
db.counters.updateOne({_id: "reviews"}, {$max: {value: NumberLong(String(reviewId))}}, {upsert: true});
print("reviews:", db.reviews.countDocuments());