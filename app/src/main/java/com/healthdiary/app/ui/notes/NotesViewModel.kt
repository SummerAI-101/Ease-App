package com.healthdiary.app.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.healthdiary.app.data.HealthRepository
import com.healthdiary.app.data.entity.NoteEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotesViewModel(private val repo: HealthRepository) : ViewModel() {

    /**
     * 全部笔记，**按创建时间倒序**（DAO 里就是 `ORDER BY createdAt DESC, id DESC`）。
     *
     * 首页的时间线、一周圆点条、搜索都从这一份算 —— 不再额外查库。
     * 笔记是「用户自己一条条写」的量级（几十到几百条），
     * 分组 / 过滤 / 找某天的心情全在内存里做，比多开几条 DAO 查询更简单也更快。
     */
    val notes: StateFlow<List<NoteEntity>> =
        repo.noteDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** 删一条。走仓库是为了留下同步墓碑，否则这条会从云端复活 */
    fun delete(note: NoteEntity) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch { repo.deleteNote(note) }
    }

    /** 撤销删除：插回原样、抹掉墓碑。细节见 [HealthRepository.restoreNote] */
    fun restore(note: NoteEntity) {
        if (!repo.canEditRecords()) return
        viewModelScope.launch { repo.restoreNote(note) }
    }
}
