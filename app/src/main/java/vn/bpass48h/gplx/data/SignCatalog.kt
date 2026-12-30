package vn.bpass48h.gplx.data

import androidx.annotation.DrawableRes
import vn.bpass48h.gplx.R

data class SignGroupRule(
    val title: String,
    val shapeRule: String,
    val meaning: String,
    @DrawableRes val iconRes: Int,
    val badgeColorRes: Int
)

data class SignPairItem(
    val id: Int,
    val title: String,
    @DrawableRes val leftIcon: Int,
    val leftCode: String,
    val leftLabel: String,
    @DrawableRes val rightIcon: Int,
    val rightCode: String,
    val rightLabel: String,
    val hackNote: String
)

data class SignReflexCard(
    @DrawableRes val iconRes: Int,
    val code: String,
    val label: String
)

object SignCatalog {

    val groupRules = listOf(
        SignGroupRule(
            "Biển CẤM",
            "Tròn • Viền đỏ • Nền trắng",
            "Điều cấm tuyệt đối (trừ xe ưu tiên với Đường cấm / Ngược chiều).",
            R.drawable.sign_group_ban,
            R.color.accent_crimson
        ),
        SignGroupRule(
            "Biển NGUY HIỂM",
            "Tam giác vàng • Viền đỏ",
            "Cảnh báo trước nguy cơ -> Giảm tốc độ, tăng cường quan sát.",
            R.drawable.sign_group_danger,
            R.color.accent_amber
        ),
        SignGroupRule(
            "Biển HIỆU LỆNH",
            "Tròn • Nền xanh lam",
            "Bắt buộc phải chấp hành theo đúng hướng/tốc độ trên biển.",
            R.drawable.sign_group_mandatory,
            R.color.accent_sky
        ),
        SignGroupRule(
            "Biển CHỈ DẪN",
            "Vuông / Chữ nhật • Nền xanh",
            "Chỉ dẫn hướng đi, làn đường, đường một chiều, tiện ích.",
            R.drawable.sign_group_guide,
            R.color.accent_emerald
        ),
        SignGroupRule(
            "Biển PHỤ",
            "Chữ nhật trắng • Viền đen",
            "Chỉ bổ sung phạm vi/khoảng cách/loại xe cho biển chính phía trên.",
            R.drawable.sign_sub_panel,
            R.color.text_secondary
        )
    )

    val confusablePairs = listOf(
        SignPairItem(
            1, "Nhường đường vs Giao đường không ưu tiên",
            R.drawable.sign_w208_yield, "W.208", "Giao với đường ưu tiên\n(Tam giác ngược -> NHƯỜNG)",
            R.drawable.sign_w207_priority_cross, "W.207", "Giao đường không ưu tiên\n(Mũi tên đậm -> ĐƯỢC ĐI)",
            "Đỉnh chúc xuống = mình ở đường nhỏ phải nhường."
        ),
        SignPairItem(
            2, "Bắt đầu đường ưu tiên vs Nhường đường",
            R.drawable.sign_i401_priority_start, "I.401", "Bắt đầu đường ưu tiên\n(Hình thoi vàng)",
            R.drawable.sign_w208_yield, "W.208", "Giao với đường ưu tiên\n(Tam giác ngược)",
            "Thoi vàng = 'vua đường' được ưu tiên tại mọi ngã tư."
        ),
        SignPairItem(
            3, "Cấm dừng & đỗ vs Chỉ cấm đỗ",
            R.drawable.sign_p130_no_stop_park, "P.130", "Cấm DỪNG và ĐỖ\n(Dấu X đỏ)",
            R.drawable.sign_p131a_no_park, "P.131a", "Cấm ĐỖ (1 gạch)\n(Vẫn được DỪNG tạm)",
            "1 gạch = cấm 1 thứ (đỗ). 2 gạch (X) = cấm cả 2!"
        ),
        SignPairItem(
            4, "Hạn chế bề ngang vs Hạn chế chiều cao",
            R.drawable.sign_p116_max_width, "P.116", "Hạn chế chiều NGANG\n(2 mũi tên trái/phải)",
            R.drawable.sign_p117_max_height, "P.117", "Hạn chế chiều CAO\n(2 mũi tên trên/dưới)",
            "Mũi tên chỉ chiều nào thì giới hạn đúng chiều đó."
        ),
        SignPairItem(
            5, "Cấm vượt vs Hết cấm vượt",
            R.drawable.sign_p125_no_overtake, "P.125", "Cấm vượt\n(Xe trái ĐỎ, phải đen)",
            R.drawable.sign_dp133_end_no_overtake, "DP.133", "Hết cấm vượt\n(Nền xám gạch chéo)",
            "Nền trắng xám + gạch chéo đen = HẾT hiệu lực cấm."
        ),
        SignPairItem(
            6, "Đường một chiều vs Hướng đi phải theo",
            R.drawable.sign_i407a_one_way, "I.407a", "Đường một chiều\n(VUÔNG xanh)",
            R.drawable.sign_r301a_go_straight, "R.301a", "Chỉ được đi thẳng\n(TRÒN xanh hiệu lệnh)",
            "Vuông = Chỉ dẫn (cấm quay đầu). Tròn = Hiệu lệnh bắt buộc."
        ),
        SignPairItem(
            7, "Cấm rẽ trái vs Cấm quay đầu (BẪY ĐỎ)",
            R.drawable.sign_p123a_no_left, "P.123a", "Cấm rẽ trái\n(KHÔNG cấm quay đầu)",
            R.drawable.sign_p124a_no_uturn, "P.124a", "Cấm quay đầu\n(KHÔNG cấm rẽ trái)",
            "Theo QCVN mới: vẽ gì cấm nấy, KHÔNG tự suy diễn!"
        ),
        SignPairItem(
            8, "Cấm cả rẽ trái & quay đầu vs Cấm rẽ phải",
            R.drawable.sign_p124c_no_left_uturn, "P.124c", "Cấm rẽ trái VÀ quay đầu\n(Biển gộp 2 mũi tên)",
            R.drawable.sign_p123b_no_right, "P.123b", "Cấm rẽ phải\n(Vẫn được quay đầu)",
            "Chỉ khi biển vẽ gộp cả 2 ký hiệu mới cấm cả 2."
        ),
        SignPairItem(
            9, "Đường cấm vs Cấm đi ngược chiều",
            R.drawable.sign_p101_road_closed, "P.101", "Đường cấm\n(Tròn trắng viền đỏ)",
            R.drawable.sign_p102_no_entry, "P.102", "Cấm đi ngược chiều\n(Đỏ gạch ngang trắng)",
            "Gạch ngang trắng = 'tường chặn' cấm đâm ngược chiều."
        ),
        SignPairItem(
            10, "Tốc độ tối đa vs Hết hạn chế tốc độ",
            R.drawable.sign_p127_speed_50, "P.127", "Tối đa 50 km/h\n(Tròn viền đỏ)",
            R.drawable.sign_dp134_end_speed_50, "DP.134", "Hết tối đa 50 km/h\n(Xám gạch chéo)",
            "Đang chạy chậm gặp biển xám gạch số -> hết giới hạn."
        ),
        SignPairItem(
            11, "Cấm vượt (mọi xe) vs Cấm xe tải vượt",
            R.drawable.sign_p125_no_overtake, "P.125", "Cấm mọi ô tô vượt\n(Xe con đỏ)",
            R.drawable.sign_p126_truck_no_overtake, "P.126", "Cấm xe TẢI vượt\n(Xe tải đỏ — xe con ĐƯỢC)",
            "P.126 xe con vẫn được vượt bình thường!"
        ),
        SignPairItem(
            12, "Bắt buộc vòng xuyến vs Cảnh báo vòng xuyến",
            R.drawable.sign_r303_roundabout, "R.303", "Nơi giao nhau vòng xuyến\n(Nhường xe bên TRÁI)",
            R.drawable.sign_w206_roundabout_warn, "W.206", "Báo trước vòng xuyến\n(Tam giác cảnh báo)",
            "Tròn xanh R.303 mới là biển buộc đi vòng & nhường TRÁI."
        ),
        SignPairItem(
            13, "Nhường xe ngược chiều vs Được ưu tiên",
            R.drawable.sign_p132_give_way_oncoming, "P.132", "Nhường xe qua đường hẹp\n(Chiều mình mũi tên ĐỎ)",
            R.drawable.sign_i406_priority_oncoming, "I.406", "Ưu tiên qua đường hẹp\n(Chiều mình mũi tên TRẮNG)",
            "Nhớ nhanh: ĐỎ = dừng nhường; XANH/TRẮNG = được đi trước."
        ),
        SignPairItem(
            14, "Cấm còi vs Biển STOP dừng lại",
            R.drawable.sign_p128_no_horn, "P.128", "Cấm bấm còi\n(Tròn kèn gạch chéo)",
            R.drawable.sign_p122_stop, "P.122", "Dừng lại (STOP)\n(Bát giác đỏ — cả xe ưu tiên!)",
            "Bát giác STOP: kể cả xe ưu tiên cũng PHẢI dừng lại."
        ),
        SignPairItem(
            15, "Rẽ phải sau biển vs Rẽ phải trước biển",
            R.drawable.sign_r301d_turn_right_only, "R.301d", "Phải rẽ phải SAU biển\n(Đặt sau ngã ba)",
            R.drawable.sign_r301b_right_before, "R.301b", "Phải rẽ phải NGAY\n(Mũi tên ngang)",
            "Mũi tên vuông góc hướng lên rồi bẻ ngang = đặt SAU giao lộ."
        )
    )

    val reflexPool: List<SignReflexCard> = listOf(
        SignReflexCard(R.drawable.sign_p101_road_closed, "P.101", "Đường cấm"),
        SignReflexCard(R.drawable.sign_p102_no_entry, "P.102", "Cấm đi ngược chiều"),
        SignReflexCard(R.drawable.sign_p103a_no_car, "P.103a", "Cấm xe ô tô"),
        SignReflexCard(R.drawable.sign_p104_no_moto, "P.104", "Cấm xe mô tô"),
        SignReflexCard(R.drawable.sign_p106a_no_truck, "P.106a", "Cấm xe ô tô tải"),
        SignReflexCard(R.drawable.sign_p107_no_truck_bus, "P.107", "Cấm ô tô khách & tải"),
        SignReflexCard(R.drawable.sign_p108_no_tractor, "P.108", "Cấm máy kéo"),
        SignReflexCard(R.drawable.sign_p120_no_trailer, "P.120", "Cấm xe kéo rơ-moóc"),
        SignReflexCard(R.drawable.sign_p116_max_width, "P.116", "Hạn chế chiều ngang"),
        SignReflexCard(R.drawable.sign_p117_max_height, "P.117", "Hạn chế chiều cao"),
        SignReflexCard(R.drawable.sign_p122_stop, "P.122", "Dừng lại (STOP)"),
        SignReflexCard(R.drawable.sign_p123a_no_left, "P.123a", "Cấm rẽ trái"),
        SignReflexCard(R.drawable.sign_p123b_no_right, "P.123b", "Cấm rẽ phải"),
        SignReflexCard(R.drawable.sign_p124a_no_uturn, "P.124a", "Cấm quay đầu xe"),
        SignReflexCard(R.drawable.sign_p124c_no_left_uturn, "P.124c", "Cấm rẽ trái & quay đầu"),
        SignReflexCard(R.drawable.sign_p125_no_overtake, "P.125", "Cấm vượt"),
        SignReflexCard(R.drawable.sign_p126_truck_no_overtake, "P.126", "Cấm xe tải vượt"),
        SignReflexCard(R.drawable.sign_p127_speed_50, "P.127", "Tốc độ tối đa 50 km/h"),
        SignReflexCard(R.drawable.sign_p128_no_horn, "P.128", "Cấm bấm còi"),
        SignReflexCard(R.drawable.sign_p130_no_stop_park, "P.130", "Cấm dừng và đỗ xe"),
        SignReflexCard(R.drawable.sign_p131a_no_park, "P.131a", "Cấm đỗ xe"),
        SignReflexCard(R.drawable.sign_p132_give_way_oncoming, "P.132", "Nhường xe ngược chiều"),
        SignReflexCard(R.drawable.sign_dp133_end_no_overtake, "DP.133", "Hết cấm vượt"),
        SignReflexCard(R.drawable.sign_dp134_end_speed_50, "DP.134", "Hết tốc độ tối đa 50"),
        SignReflexCard(R.drawable.sign_w206_roundabout_warn, "W.206", "Cảnh báo vòng xuyến"),
        SignReflexCard(R.drawable.sign_w207_priority_cross, "W.207", "Giao đường không ưu tiên"),
        SignReflexCard(R.drawable.sign_w208_yield, "W.208", "Giao với đường ưu tiên"),
        SignReflexCard(R.drawable.sign_i401_priority_start, "I.401", "Bắt đầu đường ưu tiên"),
        SignReflexCard(R.drawable.sign_i406_priority_oncoming, "I.406", "Ưu tiên qua đường hẹp"),
        SignReflexCard(R.drawable.sign_i407a_one_way, "I.407a", "Đường một chiều"),
        SignReflexCard(R.drawable.sign_r301a_go_straight, "R.301a", "Chỉ được đi thẳng"),
        SignReflexCard(R.drawable.sign_r303_roundabout, "R.303", "Đi theo vòng xuyến")
    )
}
