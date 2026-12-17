package com.healthdiary.app.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.SettingsStore
import com.healthdiary.app.data.entity.NoteEntity
import com.healthdiary.app.util.DateUtils
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 月册月初可用；保存已领取月份，删除笔记不会移除本子。 */
@OptIn(ExperimentalCoroutinesApi::class)
class NoteBooksViewModel(
    private val repo: HealthRepository,
    private val settings: SettingsStore
) : ViewModel() {

    /**
     * 让「今天」重新算一次的扳机。
     *
     * 光靠笔记和设置的变化推不出「跨月」——1 号 00:00 那一瞬间没有任何一条数据会变，
     * 但当月该发本子了。所以页面每次进来都踢一脚（[refresh]），
     * 保证月初打开时当月本子立即可用。
     */
    private val tick = MutableStateFlow(0)

    val notes: StateFlow<List<NoteEntity>> = repo.noteDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 已获得的本子月份。**只增不减** */
    val earned: StateFlow<Set<String>> =
        combine(repo.noteDao.observeAll(), settings.noteBookEarned, tick) { notes, csv, _ ->
            val stored = NoteBooks.decodeCsv(csv)
            stored to NoteBooks.mergeEarned(stored, NoteBooks.countByMonth(notes), DateUtils.today())
        }
            .onEach { (stored, merged) ->
                // 只有真的并进了新月份才写。写回会再触发一次上面的 combine，
                // 但第二次 merged == stored，走到这里就停了，不会打转
                if (merged != stored) settings.setNoteBookEarned(NoteBooks.encodeCsv(merged))
            }
            .map { it.second }
            .distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    /** 红点已经消掉的月份 */
    val seen: StateFlow<Set<String>> = settings.noteBookSeen
        .map { NoteBooks.decodeCsv(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    /**
     * 还没看过、且是**最近一次**新到手的那本。返回它用来两件事：
     * 首页画红点、进本子页时弹「9 月的本子到手了」。
     *
     * 用「最新的一本」而不是「全部」，是因为红点只是一个「有新东西」的记号，
     * 弹窗也只需要报一个月份。
     */
    fun newestUnseen(): String? = earned.value.filterNot { it in seen.value }.maxOrNull()

    /** 进过本子页 = 红点全消。不删除任何已获得的月份，只是不再提示 */
    fun markAllSeen() {
        val target = earned.value
        if (target.isEmpty()) return
        viewModelScope.launch { settings.setNoteBookSeen(NoteBooks.encodeCsv(target)) }
    }

    /** 页面每次进来踢一脚：这样「跨月」不用等数据变化也能算进 [earned] */
    fun refresh() {
        tick.value += 1
    }
}
