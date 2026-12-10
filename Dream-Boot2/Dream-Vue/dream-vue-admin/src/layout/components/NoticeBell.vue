<template>
  <!-- 顶栏消息铃铛：未读角标 + 未读列表下拉；点击条目打开详情弹窗（详情内标记已读），支持全部已读 -->
  <el-dropdown class="notice-bell" trigger="hover" @visible-change="handleVisibleChange">
    <el-tooltip content="通知公告" placement="bottom" :open-delay="300" :disabled="dropdownVisible">
      <span class="nav-action bell-trigger">
        <i class="el-icon-bell" />
        <span v-if="count > 0" class="bell-badge">{{ badgeText }}</span>
      </span>
    </el-tooltip>
    <el-dropdown-menu slot="dropdown" class="notice-bell-dropdown">
      <div class="bell-header">
        <span class="bell-title">通知公告</span>
        <span class="bell-header-actions">
          <BaseButton type="text" size="mini" :permission="PERMS.SYS.NOTICE.LIST" @click="goNoticePage">查看更多</BaseButton>
          <BaseButton v-if="count > 0" type="text" size="mini" :loading="markingAll" @click="handleReadAll">全部已读</BaseButton>
        </span>
      </div>
      <div v-loading="loading" class="bell-list">
        <div v-for="item in notices" :key="item.id" class="bell-item" @click="handleItemClick(item)">
          <el-tag class="bell-item-tag" size="mini" :type="tagType(item.noticeType)" disable-transitions>
            {{ typeLabel(item.noticeType) }}
          </el-tag>
          <!-- 标题过长省略，悬浮用 el-tooltip 展示全文（与项目内气泡提示统一） -->
          <el-tooltip :content="item.title" placement="top" :open-delay="300">
            <span class="bell-item-title">{{ item.title }}</span>
          </el-tooltip>
          <span class="bell-item-time">{{ item.createTime || '' }}</span>
        </div>
        <div v-if="!loading && !notices.length" class="bell-empty">暂无未读消息</div>
      </div>
      <!-- 阅读弹窗（简化版）：打开即由组件内部标记已读；关闭后刷新角标 -->
      <NoticeDetailDialog
        :visible.sync="detailVisible"
        :record="detailRecord"
        simple
      />
    </el-dropdown-menu>
  </el-dropdown>
</template>

<script>
import { noticeApi } from '@/api/system'
import { NOTICE_TYPES, NOTICE_TYPE_LABELS, NOTICE_TYPE_TAG_TYPES } from '@/config'

/** 下拉里最多展示的未读条数 */
const MAX_LIST_SIZE = 10
/** 轮询间隔（毫秒）：静默刷新角标 */
const POLL_INTERVAL = 60000

export default {
  name: 'NoticeBell',
  // 异步组件引用详情弹窗（views 下组件依赖 api/store，避免进入布局同步依赖链）
  components: {
    NoticeDetailDialog: () => import('@/views/system/notice/NoticeDetailDialog.vue')
  },
  data() {
    return {
      count: 0,
      notices: [],
      loading: false,
      pollTimer: null,
      detailVisible: false,
      detailRecord: null,
      markingAll: false,
      /** 下拉是否展开：展开时禁用提示气泡，避免遮挡弹层 */
      dropdownVisible: false
    }
  },
  computed: {
    badgeText() {
      return this.count > 99 ? '99+' : String(this.count)
    }
  },
  mounted() {
    this.loadUnread()
    this.pollTimer = setInterval(() => this.loadUnread(), POLL_INTERVAL)
  },
  beforeDestroy() {
    if (this.pollTimer) clearInterval(this.pollTimer)
  },
  watch: {
    /** 详情关闭后刷新：打开详情时组件内部已标记已读 */
    detailVisible(value) {
      if (!value) this.loadUnread()
    }
  },
  methods: {
    /** 拉取未读：角标与下拉列表共用一次请求 */
    loadUnread() {
      noticeApi.unread().then(res => {
        const vo = res.data || {}
        this.count = Number(vo.count) || 0
        this.notices = (vo.notices || []).slice(0, MAX_LIST_SIZE)
      }).catch(() => {})
    },
    /** 下拉展开时刷新，保证列表与角标一致 */
    handleVisibleChange(visible) {
      this.dropdownVisible = visible
      if (visible) this.loadUnread()
    },
    /** 点击条目：展示详情（详情弹窗内部幂等标记已读），关闭后统一刷新角标 */
    handleItemClick(item) {
      if (!item || !item.id) return
      this.detailRecord = item
      this.detailVisible = true
    },
    /** 全部已读：二次确认，防误触把未读清单一键清空 */
    handleReadAll() {
      this.$confirm(`确定将全部 ${this.count} 条未读消息标记为已读吗？`, '提示', {
        type: 'warning',
        confirmButtonText: '全部已读',
        cancelButtonText: '取 消'
      }).then(() => {
        this.markingAll = true
        return noticeApi.readAll().then(res => {
          const marked = Number(res.data) || 0
          if (marked > 0) {
            this.$message.success(`已标记 ${marked} 条消息为已读`)
          }
          this.loadUnread()
        }).finally(() => { this.markingAll = false })
      }).catch(() => {})
    },
    /** 跳转通知公告页面 */
    goNoticePage() {
      this.$router.push('/system/notice').catch(() => {})
    },
    /** 公告类型标签文本（未知类型回落为"通知"，映射见 config 常量 NOTICE_TYPE_LABELS） */
    typeLabel(noticeType) {
      return NOTICE_TYPE_LABELS[noticeType] || NOTICE_TYPE_LABELS[NOTICE_TYPES.NOTICE]
    },
    /** 公告类型标签颜色（映射见 config 常量 NOTICE_TYPE_TAG_TYPES） */
    tagType(noticeType) {
      return NOTICE_TYPE_TAG_TYPES[noticeType] || NOTICE_TYPE_TAG_TYPES[NOTICE_TYPES.NOTICE]
    }
  }
}
</script>

<style lang="scss" scoped>
.bell-trigger {
  position: relative;
  margin-right: 8px;

  /* 铃铛略大于常规 nav-action 图标（17px），与角标比例协调 */
  i {
    font-size: 19px;
  }
}
.bell-badge {
  position: absolute;
  top: 2px;
  right: 0;
  min-width: 16px;
  height: 16px;
  padding: 0 4px;
  box-sizing: border-box;
  border-radius: 8px;
  font-size: 10px;
  font-style: normal;
  line-height: 16px;
  text-align: center;
  color: #fff;
  background: var(--el-color-danger, #f56c6c);
  transform: translateX(40%);
}
</style>

<!-- 弹层挂在 body 下，样式需全局（非 scoped） -->
<style lang="scss">
.notice-bell-dropdown {
  /* 固定宽度：标题过长时省略号生效，避免弹层被长标题撑开 */
  width: 320px;
  max-width: 90vw;
  padding: 0 !important;

  .bell-header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    padding: 10px 14px;
    border-bottom: 1px solid var(--color-border-light, #ebeef5);

    .bell-title {
      font-size: 13px;
      font-weight: 600;
      color: var(--color-text, #303133);
    }
    .bell-header-actions {
      display: inline-flex;
      align-items: center;
      gap: 8px;
    }
  }

  .bell-list {
    /* 最多展示 10 条，不需要滚动：不设 max-height，避免出现滚动条 */
    min-height: 60px;
    border-top: 1px solid var(--color-border-light, #ebeef5);
  }

  .bell-item {
    display: flex;
    align-items: center;
    padding: 8px 14px;
    cursor: pointer;
    transition: background-color 0.2s;

    &:hover { background: var(--color-fill-light, #f5f7fa); }

    .bell-item-tag {
      flex: none;
      margin-right: 8px;
    }
    .bell-item-title {
      flex: 1;
      min-width: 0;
      font-size: 13px;
      font-weight: 600;
      color: var(--color-text, #303133);
      overflow: hidden;
      white-space: nowrap;
      text-overflow: ellipsis;
    }
    .bell-item-time {
      flex: none;
      margin-left: 12px;
      font-size: 12px;
      color: var(--color-text-secondary, #909399);
    }
  }

  .bell-empty {
    padding: 24px 0;
    text-align: center;
    font-size: 12px;
    color: var(--color-text-placeholder, #c0c4cc);
  }
}
</style>
