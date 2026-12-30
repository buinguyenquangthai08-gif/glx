package vn.bpass48h.gplx.ui.signs

import android.content.res.ColorStateList
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import vn.bpass48h.gplx.BPassApp
import vn.bpass48h.gplx.R
import vn.bpass48h.gplx.data.SignCatalog
import vn.bpass48h.gplx.data.SignReflexCard
import vn.bpass48h.gplx.databinding.ActivitySignReflexBinding

class SignReflexActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySignReflexBinding
    private lateinit var buttons: List<MaterialButton>
    private val handler = Handler(Looper.getMainLooper())

    private var timer: CountDownTimer? = null
    private var score = 0
    private var totalAnswered = 0
    private var streak = 0
    private var currentCorrectIdx = 0
    private var locked = false
    private var finished = false
    private var lastCode: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySignReflexBinding.inflate(layoutInflater)
        setContentView(binding.root)

        buttons = listOf(binding.btnOpt0, binding.btnOpt1, binding.btnOpt2, binding.btnOpt3)
        buttons.forEachIndexed { idx, btn ->
            btn.setOnClickListener { onPick(idx) }
        }

        binding.btnCloseReflex.setOnClickListener { finish() }
        binding.btnBackToSigns.setOnClickListener { finish() }
        binding.btnPlayAgain.setOnClickListener { startRound() }

        startRound()
    }

    private fun startRound() {
        score = 0
        totalAnswered = 0
        streak = 0
        locked = false
        finished = false
        binding.layoutPlay.visibility = View.VISIBLE
        binding.layoutSummary.visibility = View.GONE
        binding.tvReflexScore.text = "Đúng: 0"
        binding.tvReflexStreak.text = "Chuỗi: 0"
        binding.pbReflexTime.max = DURATION_MS.toInt()
        binding.pbReflexTime.progress = DURATION_MS.toInt()

        nextQuestion()
        timer?.cancel()
        timer = object : CountDownTimer(DURATION_MS, 50L) {
            override fun onTick(millisUntilFinished: Long) {
                binding.pbReflexTime.progress = millisUntilFinished.toInt()
                val secs = ((millisUntilFinished + 999L) / 1000L).toInt()
                binding.tvReflexTimer.text = "${secs}s"
            }

            override fun onFinish() {
                binding.pbReflexTime.progress = 0
                binding.tvReflexTimer.text = "0s"
                finishRound()
            }
        }.start()
    }

    private fun nextQuestion() {
        if (finished) return
        val pool = SignCatalog.reflexPool
        val target: SignReflexCard = pool.filter { it.code != lastCode }.random()
        lastCode = target.code
        val distractors = pool.filter { it.code != target.code }.shuffled().take(3)
        val options = (distractors + target).shuffled()
        currentCorrectIdx = options.indexOf(target)

        binding.ivReflexSign.setImageResource(target.iconRes)
        val defaultBg = ColorStateList.valueOf(ContextCompat.getColor(this, R.color.bg_surface_elevated))
        val defaultFg = ContextCompat.getColor(this, R.color.text_primary)
        options.forEachIndexed { idx, card ->
            buttons[idx].text = card.label
            buttons[idx].backgroundTintList = defaultBg
            buttons[idx].setTextColor(defaultFg)
        }
        locked = false
    }

    private fun onPick(idx: Int) {
        if (locked || finished) return
        locked = true
        totalAnswered++
        val isCorrect = idx == currentCorrectIdx
        if (isCorrect) {
            score++
            streak++
            buttons[idx].backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.accent_emerald))
            buttons[idx].setTextColor(ContextCompat.getColor(this, R.color.on_accent))
        } else {
            streak = 0
            buttons[idx].backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.accent_crimson))
            buttons[idx].setTextColor(ContextCompat.getColor(this, R.color.on_accent))
            buttons[currentCorrectIdx].backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.accent_emerald))
            buttons[currentCorrectIdx].setTextColor(ContextCompat.getColor(this, R.color.on_accent))
        }
        binding.tvReflexScore.text = "Đúng: $score"
        binding.tvReflexStreak.text = if (streak >= 2) "🔥 Chuỗi: $streak" else "Chuỗi: $streak"
        handler.postDelayed({ nextQuestion() }, if (isCorrect) 190L else 420L)
    }

    private fun finishRound() {
        finished = true
        handler.removeCallbacksAndMessages(null)
        val repo = BPassApp.repo(this)
        repo.updateBestReflexScore(score)
        val best = repo.getBestReflexScore()
        val acc = if (totalAnswered > 0) (score * 100) / totalAnswered else 0

        binding.layoutPlay.visibility = View.GONE
        binding.layoutSummary.visibility = View.VISIBLE
        binding.tvSummaryScore.text = "$score biển đúng / 30 giây"
        binding.tvSummaryDetail.text =
            "Độ chính xác: $acc% ($score/$totalAnswered lượt)\nKỷ lục cao nhất: $best biển"
    }

    override fun onDestroy() {
        timer?.cancel()
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    companion object {
        private const val DURATION_MS = 30_000L
    }
}
