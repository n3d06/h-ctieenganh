package vn.vantu.app

import android.content.Context
import org.json.JSONArray
import java.text.Normalizer

class Word(val index: Int, val text: String, val pos: String, val ipa: String, val meaning: String, val topic: String) {
    val posName get() = POS[pos] ?: ""
    val plain by lazy(LazyThreadSafetyMode.NONE) { strip(meaning) }
}

private val POS = mapOf(
    "n" to "danh từ", "v" to "động từ", "adj" to "tính từ", "adv" to "trạng từ", "prep" to "giới từ",
    "pron" to "đại từ", "conj" to "liên từ", "det" to "từ hạn định", "int" to "thán từ", "num" to "số từ",
    "aux" to "trợ động từ", "phr" to "cụm từ",
)

fun strip(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").replace('đ', 'd')

/** Bộ từ, đọc từ data.js dùng chung với trang web: mỗi dòng là một mảng JSON. */
class Dictionary(val words: List<Word>) {
    val byText = words.associateBy { it.text }
    val byTopic = words.groupBy { it.topic }

    fun search(query: String, limit: Int = 60): List<Word> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val plain = strip(q)
        val accented = plain != q
        return words.mapNotNull { w ->
            val text = w.text.lowercase()
            val meaning = (if (accented) w.meaning.lowercase() else w.plain).replace(Regex("[,;()]"), " ")
            val rank = when {
                text == q -> 0
                text.startsWith(q) -> 1
                " $meaning ".contains(" $q ") -> 2
                text.contains(q) -> 3
                else -> return@mapNotNull null
            }
            rank to w
        }.sortedBy { it.first }.take(limit).map { it.second }
    }

    companion object {
        fun load(context: Context): Dictionary {
            val list = ArrayList<Word>(10_000)
            context.assets.open("data.js").bufferedReader().useLines { lines ->
                for (line in lines) if (line.startsWith("[\"")) {
                    val a = JSONArray(line.trimEnd(','))
                    val topic = a.getString(4)
                    list += Word(list.size, a.getString(0), a.getString(1), a.getString(2), a.getString(3), if (topic in TOPICS) topic else "chung")
                }
            }
            return Dictionary(list)
        }
    }
}

val GROUPS: List<Pair<String, Map<String, String>>> = listOf(
    "Nói được ngay" to mapOf("nentang" to "Từ nền tảng", "giaotiep" to "Cụm giao tiếp", "cumdongtu" to "Cụm động từ", "trangtu" to "Trạng từ", "soluong" to "Số và lượng", "thoigian" to "Thời gian"),
    "Con người" to mapOf("giadinh" to "Gia đình", "connguoi" to "Người quanh ta", "cothe" to "Cơ thể", "suckhoe" to "Sức khỏe", "camxuc" to "Cảm xúc", "tinhcach" to "Tính cách", "quanao" to "Quần áo, làm đẹp"),
    "Đời sống" to mapOf("anuong" to "Ăn uống", "nhacua" to "Nhà cửa", "tienbac" to "Tiền bạc, mua bán", "giaothong" to "Đi lại, giao thông", "thethao" to "Thể thao, giải trí", "giaoduc" to "Học hành", "nghenghiep" to "Nghề nghiệp", "congnghe" to "Công nghệ", "maymoc" to "Đồ vật, dụng cụ"),
    "Thế giới" to mapOf("diadiem" to "Địa điểm", "thiennhien" to "Thiên nhiên", "thoitiet" to "Thời tiết, mùa", "dongvat" to "Động vật", "chatlieu" to "Chất liệu", "mausac" to "Màu sắc"),
    "Hành động" to mapOf("v-dichuyen" to "Di chuyển", "v-taychan" to "Thao tác tay chân", "v-noi" to "Nói và truyền đạt", "v-suynghi" to "Suy nghĩ, quyết định", "v-chonhan" to "Cho, nhận, sở hữu", "v-sinhhoat" to "Sinh hoạt hằng ngày", "v-taora" to "Tạo ra, biểu diễn", "v-thaydoi" to "Thay đổi", "v-xahoi" to "Làm việc với người khác", "v-trangthai" to "Tồn tại, trạng thái", "giacquan" to "Nhìn, nghe, cảm nhận"),
    "Xã hội và ý tưởng" to mapOf("tinhtu" to "Tính từ miêu tả", "tinhchat" to "Tính chất, đặc điểm", "trangthai" to "Tình trạng", "suynghi" to "Ý nghĩ, khái niệm", "ngonngu" to "Ngôn ngữ, thông tin", "hoatdong" to "Hoạt động", "sukien" to "Sự kiện", "xahoi" to "Tổ chức, cộng đồng", "luatphap" to "Luật pháp, quân sự", "chung" to "Từ chung"),
)
val TOPICS: Map<String, String> = GROUPS.fold(emptyMap()) { all, g -> all + g.second }
