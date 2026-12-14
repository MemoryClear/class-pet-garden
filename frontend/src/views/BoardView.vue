<template>
  <div class="bd-page">
    <div class="bd-inner">
      <div class="bd-header">
        <div class="bd-brand">
          <span class="bd-logo">🌸</span>
          <h1>公开看板</h1>
        </div>
        <div class="bd-head-actions">
          <button
            class="bd-mode-btn"
            type="button"
            :title="isDark ? '切换到亮色外观' : '切换到深色外观'"
            :aria-label="isDark ? '切换到亮色外观' : '切换到深色外观'"
            @click="toggleMode"
          >{{ isDark ? '☀️' : '🌙' }}</button>
          <router-link to="/" class="bd-back">返回登录</router-link>
        </div>
      </div>

      <div v-if="loading" class="bd-loading">加载中...</div>

      <div v-else-if="teachers.length === 0" class="bd-empty">
        <div class="bd-empty-icon">📭</div>
        <p>暂无班级添加到看板</p>
        <p class="bd-hint">教师在「班级管理」中开启「加入公开看板」后，看板会显示该班级</p>
      </div>

      <template v-else>
        <div class="bd-tabs">
          <button
            v-for="t in teachers"
            :key="t.id"
            :class="['bd-tab', { active: selectedId === t.id }]"
            @click="selectTeacher(t.id)"
          >
            <span class="bd-tab-name">{{t.className || '未命名班级'}}</span>
            <span v-if="t.systemName" class="bd-tab-system">{{t.systemName}}</span>
          </button>
        </div>

        <div v-if="loadingLeaderboard" class="bd-loading">加载排行榜...</div>
        <div v-else-if="leaderboard.length === 0" class="bd-empty">
          <div class="bd-empty-icon">🐣</div>
          <p>该班级暂无学生上榜</p>
        </div>
        <ol v-else class="bd-list">
          <li
            v-for="(s, idx) in leaderboard"
            :key="s.id"
            class="bd-item"
            @click="openStudent(s)"
          >
            <span :class="['bd-medal', `bd-medal-${idx + 1}`]">{{idx + 1}}</span>
            <img v-if="s.petIcon" :src="isVisible(s.id || s.name) ? s.petIcon : placeholderSrc" class="bd-pet" :class="{ 'bd-pet--loaded': isVisible(s.id || s.name) }" :alt="s.petName" loading="lazy" decoding="async" :ref="el => registerImage(el, s.id || s.name)" @error="onPetIconError" />
            <span v-else class="bd-pet bd-pet-ph">❓</span>
            <div class="bd-item-info">
              <div class="bd-item-name">{{s.name}}</div>
              <div class="bd-item-no">#{{s.studentNo}}</div>
            </div>
            <div class="bd-item-food">
              <span class="bd-food-icon">🍱</span>
              <span class="bd-food-num">{{s.food || 0}}</span>
            </div>
          </li>
        </ol>
      </template>
    </div>

    <!-- 学生详情侧栏 -->
    <transition name="bd-slide">
      <div v-if="selectedStudent" class="bd-overlay" @click.self="closeStudent">
        <div class="bd-drawer">
          <button class="bd-close" @click="closeStudent">×</button>
          <div class="bd-shead">
            <img v-if="selectedStudent.pet?.icon" :src="isVisible(selectedStudent.id) ? selectedStudent.pet.icon : placeholderSrc" class="bd-pet-big" :class="{ 'bd-pet-big--loaded': isVisible(selectedStudent.id) }" :alt="selectedStudent.pet.name" loading="lazy" decoding="async" :ref="el => registerImage(el, selectedStudent.id)" />
            <span v-else class="bd-pet-big bd-pet-ph">❓</span>
            <div class="bd-sinfo">
              <h2>{{selectedStudent.name}}</h2>
              <div class="bd-meta">
                <span>#{{selectedStudent.studentNo}}</span>
                <span>🍱 {{selectedStudent.food || 0}}</span>
                <span v-if="selectedStudent.pet?.name">｜ {{selectedStudent.pet.name}}</span>
              </div>
            </div>
          </div>

          <div v-if="loadingDetail" class="bd-loading-sm">加载中...</div>

          <div v-else class="bd-records">
            <h3 class="bd-section">📊 近期明细</h3>
            <div v-if="selectedStudent.scores?.length === 0" class="bd-empty-sm">暂无记录</div>
            <ul v-else class="bd-records-list">
              <li v-for="r in selectedStudent.scores" :key="r.id" class="bd-rec-item">
                <span class="bd-rec-icon">{{r.icon || '📝'}}</span>
                <div class="bd-rec-body">
                  <div class="bd-rec-name">{{r.name}}</div>
                  <div class="bd-rec-time">{{formatTime(r.createdAt)}}</div>
                </div>
                <span :class="['bd-rec-point', r.point > 0 ? 'bd-pos' : 'bd-neg']">
                  {{r.point > 0 ? '+' : ''}}{{r.point}}
                </span>
              </li>
            </ul>

            <h3 class="bd-section">🎁 礼物动向</h3>
            <div v-if="selectedStudent.gifts?.length === 0" class="bd-empty-sm">暂无礼物</div>
            <ul v-else class="bd-records-list">
              <li v-for="g in selectedStudent.gifts" :key="g.id" class="bd-rec-item">
                <span class="bd-rec-icon">{{g.itemIcon || '🎁'}}</span>
                <div class="bd-rec-body">
                  <div class="bd-rec-name">{{g.itemName}}</div>
                  <div class="bd-rec-time">
                    <span v-if="g.giftToName">→ 赠送给 {{g.giftToName}}</span>
                    <span v-else-if="g.giftFromName">来自 {{g.giftFromName}}</span>
                    <span v-else>自己购买</span>
                    ・{{formatTime(g.createdAt)}}
                  </div>
                </div>
              </li>
            </ul>
          </div>
        </div>
      </div>
    </transition>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import axios from 'axios'
import { useLazyImages } from '../composables/useLazyImages.js'
import { useAppStore } from '../stores/app.js'
import { useAuthStore } from '../stores/auth.js'
import { currentMode, setGuestMode, setStudentMode } from '../composables/useAppearance.js'

const { isVisible, registerImage, placeholderSrc } = useLazyImages()
const appStore = useAppStore()
const authStore = useAuthStore()

const teachers = ref([])
const selectedId = ref(null)
const leaderboard = ref([])
const selectedStudent = ref(null)
const loading = ref(true)
const loadingLeaderboard = ref(false)
const loadingDetail = ref(false)

// 看板是免登录页面，外观默认跟登录页那个开关走；
// 若已登录（教师从侧栏打开），则改账号设置，保持与后台一致。
const isDark = computed(() => currentMode.value === 'dark')

async function toggleMode() {
  const next = isDark.value ? 'light' : 'dark'
  if (!authStore.isLoggedIn) {
    setGuestMode(next)
    return
  }
  if (authStore.role === 'student') setStudentMode(next)
  try {
    await appStore.updateSettings({ themeMode: next })
  } catch (e) {
    setGuestMode(next)
  }
}

const formatTime = (iso) => {
  if (!iso) return ''
  const d = new Date(iso)
  if (isNaN(d)) return iso
  const pad = (n) => String(n).padStart(2, '0')
  return `${d.getMonth() + 1}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}`
}

const fetchTeachers = async () => {
  loading.value = true
  try {
    const { data } = await axios.get('/api/board/classes')
    teachers.value = data || []
    if (teachers.value.length > 0) {
      selectTeacher(teachers.value[0].id)
    }
  } catch (e) {
    console.error('fetchTeachers failed', e)
    teachers.value = []
  } finally {
    loading.value = false
  }
}

const selectTeacher = async (id) => {
  selectedId.value = id
  loadingLeaderboard.value = true
  leaderboard.value = []
  try {
    const { data } = await axios.get(`/api/board/classes/${id}/leaderboard`)
    leaderboard.value = data || []
  } catch (e) {
    console.error('fetch leaderboard failed', e)
    leaderboard.value = []
  } finally {
    loadingLeaderboard.value = false
  }
}

const openStudent = async (student) => {
  selectedStudent.value = student
  loadingDetail.value = true
  try {
    const { data } = await axios.get(`/api/board/classes/${selectedId.value}/students/${student.id}/records`)
    selectedStudent.value = { ...student, ...data }
  } catch (e) {
    console.error('fetch student records failed', e)
    selectedStudent.value = {
      ...student,
      scores: [],
      gifts: [],
      error: '记录加载失败'
    }
  } finally {
    loadingDetail.value = false
  }
}

const closeStudent = () => {
  selectedStudent.value = null
}

const onPetIconError = (e) => {
  e.target.style.display = 'none'
}

onMounted(() => {
  fetchTeachers()
})
</script>

<style scoped>
/* ============================================================
 * 公开看板：自带一套暖色「看板」配色变量（不依赖 tokens 的中性色）
 * 亮/暗两套都在本文件里，类名统一加 bd- 前缀，
 * 避免被 styles/dark.css 里针对 .rank-list / .record-* 等通用类的
 * 补丁误伤（此前深色下就出现过白卡 + 深底 + 灰字的混合态）。
 * ============================================================ */
.bd-page {
  /* ---- 亮色 ---- */
  --bd-page-bg: linear-gradient(180deg, #fff7ed 0%, #fef3c7 100%);
  --bd-surface: #ffffff;
  --bd-surface-2: #fffaf4;
  --bd-line: #fed7aa;
  --bd-divider: #f6e3cd;
  --bd-card-border: transparent;
  --bd-ink: #292524;
  --bd-ink-2: #78716c;
  --bd-ink-3: #a8a29e;
  --bd-title: #9a3412;
  --bd-accent: #ea580c;
  --bd-shadow: 0 2px 8px rgba(251, 146, 60, .10);
  --bd-shadow-hover: 0 8px 20px rgba(251, 146, 60, .18);
  --bd-medal-bg: #f5f5f4;
  --bd-medal-fg: #78716c;
  --bd-pet-bg: #fff7ed;
  --bd-close-bg: rgba(255, 255, 255, .85);
  --bd-close-fg: #78716c;
  --bd-overlay: rgba(41, 37, 36, .42);

  min-height: 100vh;
  min-height: 100dvh;
  background: var(--bd-page-bg);
  color: var(--bd-ink);
  padding: 24px 16px 64px;
  transition: background .25s ease, color .25s ease;
}

/* ---- 深色：暖黑底 + 提亮的橙色强调，保留看板的暖色个性 ---- */
html[data-mode="dark"] .bd-page {
  --bd-page-bg:
    radial-gradient(900px 460px at 50% -12%, rgba(251, 146, 60, .12), rgba(251, 146, 60, 0) 62%),
    linear-gradient(180deg, #17130F 0%, #0D0C0B 100%);
  --bd-surface: #1B1917;
  --bd-surface-2: #232019;
  --bd-line: #3A332A;
  --bd-divider: #2C2721;
  --bd-card-border: #2B2621;
  --bd-ink: #F1EDE7;
  --bd-ink-2: #B5ADA2;
  --bd-ink-3: #8A8278;
  --bd-title: #FDBA74;
  --bd-accent: #FB923C;
  --bd-shadow: 0 2px 10px rgba(0, 0, 0, .45);
  --bd-shadow-hover: 0 10px 24px rgba(0, 0, 0, .55);
  --bd-medal-bg: #262220;
  --bd-medal-fg: #B5ADA2;
  --bd-pet-bg: #262220;
  --bd-close-bg: rgba(255, 255, 255, .08);
  --bd-close-fg: #B5ADA2;
  --bd-overlay: rgba(0, 0, 0, .62);
}

.bd-inner {
  max-width: 720px;
  margin: 0 auto;
}

.bd-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 12px;
  margin-bottom: 24px;
}

.bd-brand {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 0;
}

.bd-logo {
  font-size: 32px;
  line-height: 1;
}

.bd-header h1 {
  margin: 0;
  font-size: 24px;
  color: var(--bd-title);
  letter-spacing: .5px;
}

.bd-head-actions {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-shrink: 0;
}

.bd-mode-btn {
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: 1px solid var(--bd-line);
  background: var(--bd-surface);
  color: var(--bd-ink-2);
  font-size: 15px;
  line-height: 1;
  cursor: pointer;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: background .18s ease, border-color .18s ease, transform .18s ease;
}

.bd-mode-btn:hover {
  border-color: var(--bd-accent);
  transform: translateY(-1px);
}

.bd-back {
  background: var(--bd-surface);
  color: var(--bd-title);
  padding: 8px 16px;
  border-radius: 999px;
  text-decoration: none;
  font-size: 14px;
  border: 1px solid var(--bd-line);
  white-space: nowrap;
  transition: border-color .18s ease, box-shadow .18s ease;
}

.bd-back:hover {
  border-color: var(--bd-accent);
  box-shadow: var(--bd-shadow);
}

.bd-loading,
.bd-empty {
  text-align: center;
  padding: 60px 16px;
  color: var(--bd-ink-2);
}

.bd-empty-icon {
  font-size: 48px;
  margin-bottom: 16px;
}

.bd-hint {
  font-size: 13px;
  color: var(--bd-ink-3);
  margin-top: 8px;
}

/* ---- 班级切换 ---- */
.bd-tabs {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
  margin-bottom: 20px;
}

.bd-tab {
  background: var(--bd-surface);
  border: 2px solid var(--bd-line);
  border-radius: 14px;
  padding: 10px 16px;
  cursor: pointer;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 2px;
  min-width: 100px;
  color: var(--bd-ink-2);
  transition: transform .2s ease, background .2s ease, border-color .2s ease;
}

.bd-tab:hover {
  transform: translateY(-1px);
  border-color: var(--bd-accent);
}

.bd-tab.active {
  background: linear-gradient(135deg, #fb923c, #f97316);
  border-color: #ea580c;
  color: #fff;
  box-shadow: 0 6px 16px rgba(249, 115, 22, .28);
}

.bd-tab-name {
  font-weight: 600;
  font-size: 14px;
}

.bd-tab-system {
  font-size: 11px;
  opacity: .7;
}

.bd-tab.active .bd-tab-system {
  opacity: 1;
}

/* ---- 排行榜 ---- */
.bd-list {
  list-style: none;
  padding: 0;
  margin: 0;
}

.bd-item {
  display: flex;
  align-items: center;
  gap: 12px;
  background: var(--bd-surface);
  border: 1px solid var(--bd-card-border);
  border-radius: 14px;
  padding: 12px 16px;
  margin-bottom: 10px;
  box-shadow: var(--bd-shadow);
  cursor: pointer;
  transition: transform .15s ease, box-shadow .15s ease, background .2s ease;
}

.bd-item:hover {
  transform: translateX(4px);
  box-shadow: var(--bd-shadow-hover);
}

.bd-medal {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  font-weight: 700;
  font-size: 14px;
  flex-shrink: 0;
}

.bd-medal-1 {
  background: linear-gradient(135deg, #fde68a, #f59e0b);
  color: #78350f;
}
.bd-medal-2 {
  background: linear-gradient(135deg, #e5e7eb, #9ca3af);
  color: #1f2937;
}
.bd-medal-3 {
  background: linear-gradient(135deg, #fed7aa, #c2410c);
  color: #fff;
}
.bd-medal:not(.bd-medal-1):not(.bd-medal-2):not(.bd-medal-3) {
  background: var(--bd-medal-bg);
  color: var(--bd-medal-fg);
}

.bd-pet {
  width: 44px;
  height: 44px;
  border-radius: 50%;
  object-fit: contain;
  background: var(--bd-pet-bg);
  flex-shrink: 0;
  transition: opacity .2s ease;
}

/* 只有真实图片走淡入，占位不隐藏 */
img.bd-pet {
  opacity: 0;
}
img.bd-pet.bd-pet--loaded {
  opacity: 1;
}

.bd-pet-ph {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  font-size: 18px;
}

.bd-item-info {
  flex: 1;
  min-width: 0;
}

.bd-item-name {
  font-weight: 600;
  font-size: 15px;
  color: var(--bd-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bd-item-no {
  font-size: 12px;
  color: var(--bd-ink-3);
  font-family: ui-monospace, SFMono-Regular, Menlo, monospace;
}

.bd-item-food {
  display: flex;
  align-items: center;
  gap: 4px;
  font-weight: 600;
  color: var(--bd-accent);
  flex-shrink: 0;
}

.bd-food-num {
  font-size: 16px;
  font-variant-numeric: tabular-nums;
}

/* ---- 学生详情抽屉 ---- */
.bd-overlay {
  position: fixed;
  inset: 0;
  background: var(--bd-overlay);
  display: flex;
  justify-content: flex-end;
  z-index: 50;
}

.bd-drawer {
  background: var(--bd-page-bg), var(--bd-surface);
  background-color: var(--bd-surface);
  width: 90%;
  max-width: 420px;
  height: 100%;
  /* 抽屉外层不滚动，由内层明细/礼物列表各自独立滚动 */
  overflow: hidden;
  padding: 24px 16px;
  position: relative;
  display: flex;
  flex-direction: column;
  border-left: 1px solid var(--bd-card-border);
  box-shadow: -12px 0 40px rgba(0, 0, 0, .28);
}

.bd-close {
  position: absolute;
  top: 12px;
  right: 12px;
  width: 36px;
  height: 36px;
  border-radius: 50%;
  border: none;
  background: var(--bd-close-bg);
  font-size: 22px;
  line-height: 1;
  cursor: pointer;
  color: var(--bd-close-fg);
}

.bd-shead {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 16px 0;
  border-bottom: 1px dashed var(--bd-divider);
  margin-bottom: 20px;
}

.bd-pet-big {
  width: 64px;
  height: 64px;
  border-radius: 50%;
  object-fit: contain;
  background: var(--bd-pet-bg);
  flex-shrink: 0;
}

.bd-sinfo {
  min-width: 0;
}

.bd-sinfo h2 {
  margin: 0;
  font-size: 20px;
  color: var(--bd-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bd-meta {
  font-size: 13px;
  color: var(--bd-ink-2);
  display: flex;
  gap: 8px;
  margin-top: 4px;
  flex-wrap: wrap;
}

.bd-section {
  font-size: 15px;
  color: var(--bd-title);
  margin: 16px 0 10px;
  flex-shrink: 0;
}

/* 明细 + 礼物合并成一个滚动区：
   原先两个列表各自 flex:1 平分高度，记录少时中间会空出一大块 */
.bd-records {
  flex: 1 1 auto;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  padding-right: 2px;
  scrollbar-width: thin;
  scrollbar-color: var(--bd-line) transparent;
}

.bd-records::-webkit-scrollbar {
  width: 6px;
}
.bd-records::-webkit-scrollbar-track {
  background: transparent;
}
.bd-records::-webkit-scrollbar-thumb {
  background: var(--bd-line);
  border-radius: 3px;
}
.bd-records::-webkit-scrollbar-thumb:hover {
  background: var(--bd-accent);
}

.bd-records .bd-section:first-child {
  margin-top: 0;
}

.bd-records-list {
  list-style: none;
  padding: 0;
  margin: 0;
}

.bd-rec-item {
  display: flex;
  align-items: center;
  gap: 10px;
  background: var(--bd-surface-2);
  border: 1px solid var(--bd-card-border);
  border-radius: 10px;
  padding: 10px 12px;
  margin-bottom: 6px;
}

.bd-rec-icon {
  font-size: 20px;
  flex-shrink: 0;
}

.bd-rec-body {
  flex: 1;
  min-width: 0;
}

.bd-rec-name {
  font-size: 13px;
  font-weight: 500;
  color: var(--bd-ink);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.bd-rec-time {
  font-size: 11px;
  color: var(--bd-ink-3);
  margin-top: 2px;
}

.bd-rec-point {
  font-weight: 700;
  font-size: 14px;
  flex-shrink: 0;
  font-variant-numeric: tabular-nums;
}

.bd-rec-point.bd-pos {
  color: var(--good);
}

.bd-rec-point.bd-neg {
  color: var(--bd-accent);
}

.bd-empty-sm {
  text-align: center;
  color: var(--bd-ink-3);
  padding: 16px;
  font-size: 13px;
  background: var(--bd-surface-2);
  border-radius: 10px;
}

.bd-loading-sm {
  text-align: center;
  color: var(--bd-ink-3);
  padding: 24px;
  font-size: 13px;
}

/* 抽屉动画 */
.bd-slide-enter-active,
.bd-slide-leave-active {
  transition: opacity .25s;
}
.bd-slide-enter-active .bd-drawer,
.bd-slide-leave-active .bd-drawer {
  transition: transform .25s ease;
}
.bd-slide-enter-from,
.bd-slide-leave-to {
  opacity: 0;
}
.bd-slide-enter-from .bd-drawer,
.bd-slide-leave-to .bd-drawer {
  transform: translateX(100%);
}

@media (max-width: 560px) {
  .bd-page {
    padding: 18px 12px 48px;
  }
  .bd-header {
    margin-bottom: 18px;
  }
  .bd-header h1 {
    font-size: 20px;
  }
  .bd-logo {
    font-size: 26px;
  }
  .bd-item {
    gap: 10px;
    padding: 10px 12px;
  }
  .bd-drawer {
    width: 100%;
    max-width: none;
  }
}
</style>
