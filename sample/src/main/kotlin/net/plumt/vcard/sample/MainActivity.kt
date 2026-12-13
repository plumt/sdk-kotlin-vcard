package net.plumt.vcard.sample

import android.app.Activity
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import net.plumt.vcard.FakeVCardCodec
import net.plumt.vcard.VCard
import net.plumt.vcard.VCardCodec
import net.plumt.vcard.VCardParseError
import net.plumt.vcard.VCardParseResult
import net.plumt.vcard.VCardPhoneType

/** 공개 함수를 불러 결과를 화면에 쌓는다. R8 결과물에서 같은 값이 나오는지 본다. */
class MainActivity : Activity() {

    private val codec: VCardCodec = VCardCodec.create()
    private lateinit var log: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        log = TextView(this).apply { setText(R.string.ready) }
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(Button(this).apply { setText(R.string.run_all); setOnClickListener { runAll() } })
        column.addView(log)
        // target 35 이상은 edge-to-edge 가 강제라 시스템 바 높이만큼 비켜 둔다
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(column) })
    }

    private fun runAll() {
        val card = VCard.builder()
            .familyName("홍").givenName("길동").company("예시상사")
            .addPhone("010-1234-5678").addPhone("02-123-4567", VCardPhoneType.Work)
            .addEmail("hong@example.com").note("a;b,c\n둘째 줄")
            .build()
        val text = codec.encode(card)
        val back = (codec.decode(text) as? VCardParseResult.Success)?.card
        val failure = (codec.decode("") as? VCardParseResult.Failure)?.error
        val fake = FakeVCardCodec().also { it.encode(card) }
        log.text = buildString {
            appendLine("encode 줄 수: ${text.split("\r\n").size - 1}")
            appendLine("왕복 같음: ${back?.familyName == "홍" && back.phones.size == 2}")
            appendLine("빈 글: ${failure == VCardParseError.Empty}")
            appendLine("가짜 호출: ${fake.calls}")
        }
    }
}
