<script setup lang="ts">
import { computed, nextTick, onActivated, onMounted, ref } from 'vue'
import { deletePersonal, personalPage, type PrivateExperiment } from '../api/experiments'
import { editPersonal, forgetPersonal } from '../api/useExperimentHistory'

import { algorithms } from '../algorithms'

const props = defineProps<{ user: string }>()
const key = 'ml-lab-last-algorithm:' + props.user
const switcher = ref<HTMLElement | null>(null)
const selected = ref(algorithms.find(item => item.id === sessionStorage.getItem(key)) ?? algorithms[0])
const page = ref(1)
const total = ref(0)
const pages = computed(() => Math.max(1, Math.ceil(total.value / 10)))
const records = ref<PrivateExperiment[]>([])
const loading = ref(false)
const deleting = ref(false)
const confirming = ref<number | null>(null)
const error = ref('')
const date = new Intl.DateTimeFormat('zh-CN', { dateStyle: 'medium', timeStyle: 'short' })
const percent = new Intl.NumberFormat('zh-CN', { style: 'percent', maximumFractionDigits: 1 })
let request = 0

function format(record: PrivateExperiment) {
  if (selected.value.id === 'pca' && record.step === 1) return '已计算协方差'
  if (selected.value.id === 'dbscan') return record.metricValue + ' 个簇'
  return 'percent' in selected.value && selected.value.percent ? percent.format(record.metricValue) : record.metricValue.toFixed(4)
}

async function load(number: number) {
  const token = ++request
  loading.value = true
  error.value = ''
  confirming.value = null
  records.value = []
  page.value = number
  try {
    const data = await personalPage(selected.value.id, number)
    if (request !== token) return
    total.value = data.total
    if (number > pages.value) {
      void load(pages.value)
      return
    }
    records.value = data.records
  } catch (failure) {
    if (request === token) error.value = failure instanceof Error ? failure.message : '读取失败。'
  } finally {
    if (request === token) loading.value = false
  }
}

function choose(item: typeof algorithms[number]) {
  selected.value = item
  sessionStorage.setItem(key, item.id)
  void nextTick(revealSelection)
  void load(1)
}

function revealSelection() {
  const strip = switcher.value
  const active = strip?.querySelector<HTMLElement>('button[aria-pressed="true"]')
  if (!strip || !active) return
  const bounds = strip.getBoundingClientRect()
  const button = active.getBoundingClientRect()
  if (button.left < bounds.left) strip.scrollLeft += button.left - bounds.left
  if (button.right > bounds.right) strip.scrollLeft += button.right - bounds.right
}

async function remove(id: number) {
  if (deleting.value || confirming.value !== id) return
  deleting.value = true
  error.value = ''
  try {
    await deletePersonal(selected.value.id, id)
    forgetPersonal(selected.value.id, id)
    await load(records.value.length === 1 ? Math.max(1, page.value - 1) : page.value)
  } catch (failure) {
    error.value = failure instanceof Error ? failure.message : '删除失败，请重试。'
  } finally {
    deleting.value = false
  }
}

onMounted(() => {
  revealSelection()
  void load(1)
})
onActivated(() => { if (!loading.value && !deleting.value) void load(page.value) })
</script>

<template>
  <section class="panel personal-table" aria-label="个人实验列表">
    <div ref="switcher" class="algorithm-switch" role="group" aria-label="切换算法">
      <button v-for="item in algorithms" :key="item.id" type="button" :aria-pressed="selected.id === item.id"
        :disabled="deleting" @click="choose(item)">{{ item.title }}</button>
    </div>
    <div class="row-heading"><h2>{{ selected.title }}</h2><span v-if="!loading && !error">共 {{ total }} 条</span></div>
    <p v-if="error" role="alert" class="error-text">{{ error }} <button class="secondary" @click="load(page)">重新读取</button></p>
    <p v-if="loading" role="status">正在读取个人实验…</p>
    <p v-else-if="!records.length && !error">你还没有保存过这个算法的实验。</p>
    <table v-if="records.length">
      <thead><tr><th>实验编号</th><th>创建时间</th><th>进度</th><th>{{ selected.metric }}</th><th>操作</th></tr></thead>
      <tbody>
        <tr v-for="record in records" :key="record.id">
          <th scope="row">#{{ record.id }}</th>
          <td><time :datetime="record.createdAt">{{ date.format(new Date(record.createdAt)) }}</time></td>
          <td>第 {{ record.step }} 步</td>
          <td :data-title="selected.metric">{{ format(record) }}</td>
          <td>
            <div v-if="confirming === record.id" class="operations">
              <button class="danger" :disabled="deleting" @click="remove(record.id)">确认删除</button>
              <button :disabled="deleting" @click="confirming = null">取消</button>
            </div>
            <div v-else class="operations">
              <button :disabled="deleting" @click="editPersonal(selected.id, record.id)">修改</button>
              <button class="danger" :disabled="deleting" @click="confirming = record.id">删除</button>
            </div>
          </td>
        </tr>
      </tbody>
    </table>
    <footer v-if="total > 10 && !error">
      <button :disabled="loading || deleting || page <= 1" @click="load(page - 1)">上一页</button>
      <span>第 {{ page }} / {{ pages }} 页</span>
      <button :disabled="loading || deleting || page >= pages" @click="load(page + 1)">下一页</button>
    </footer>
  </section>
</template>

<style scoped>
.personal-table { font-size: 14px; }
.personal-table button { margin: 0; padding: 8px 12px; width: auto; color: var(--accent); background: var(--soft-accent); font-size: 13px; }
.algorithm-switch, .operations, footer, .row-heading { display: flex; align-items: center; gap: 8px; }
.algorithm-switch { flex-wrap: wrap; padding: 4px 0 12px; }
.algorithm-switch button { white-space: nowrap; flex: auto; color: var(--muted); background: #f1f5f4; border-color: var(--border); padding: 9px 8px; }
.algorithm-switch button[aria-pressed=true] { color: white; background: var(--accent); }
.row-heading { justify-content: space-between; margin: 16px 0; }
.row-heading span, footer, time { color: var(--muted); }
table { width: 100%; border-collapse: collapse; text-align: left; font-variant-numeric: tabular-nums; }
td, th { padding: 13px 9px; border-bottom: 1px solid var(--border); }
thead { background: #f5f8f7; color: var(--muted); }
.operations { flex-wrap: wrap; }
.personal-table .danger { color: #a53934; background: #fff1ee; }
footer { justify-content: flex-end; margin-top: 18px; }
@media (max-width: 740px) {
  .algorithm-switch { flex-wrap: nowrap; overflow-x: auto; }
  .algorithm-switch button { flex: none; }
  thead { position: absolute; clip-path: inset(50%); width: 1px; height: 1px; overflow: hidden; }
  table, tbody { display: block; }
  tr { display: grid; grid-template-columns: auto 1fr; gap: 9px; border-top: 1px solid var(--border); padding: 15px 0; }
  td, th { border: none; padding: 0; }
  td:nth-child(4), td:last-child { grid-column: 1 / -1; }
  td:nth-child(4)::before { content: attr(data-title) ' '; color: var(--muted); }
  footer { justify-content: space-between; }
}
</style>
