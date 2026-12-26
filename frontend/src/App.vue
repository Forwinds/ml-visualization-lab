<script setup lang="ts">
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import LabShell from './components/LabShell.vue'
import LabBackground from './components/LabBackground.vue'
import AccountMenu from './components/AccountMenu.vue'
import PortalPage from './components/PortalPage.vue'
import DecisionTreeWorkbench from './DecisionTreeWorkbench.vue'
import KnnWorkbench from './KnnWorkbench.vue'
import KMeansWorkbench from './KMeansWorkbench.vue'
import LabelPropagationWorkbench from './LabelPropagationWorkbench.vue'
import LogisticRegressionWorkbench from './LogisticRegressionWorkbench.vue'
import LinearRegressionWorkbench from './LinearRegressionWorkbench.vue'
import SvmWorkbench from './SvmWorkbench.vue'
import DbscanWorkbench from './DbscanWorkbench.vue'
import PcaWorkbench from './PcaWorkbench.vue'
import { algorithmAt, historyAnchor, labAnchor, type AlgorithmId } from './algorithms'

const section = ref('home')
const lastLab = ref('workbench')
const portal = computed(() => ['home', 'profile', 'account'].includes(section.value))
const level = computed(() => section.value === 'home' ? 0 : portal.value ? 2 : 1)
const workbenches = {
  'linear-regression': LinearRegressionWorkbench,
  'k-means': KMeansWorkbench,
  'label-propagation': LabelPropagationWorkbench,
  knn: KnnWorkbench,
  'decision-tree': DecisionTreeWorkbench,
  'logistic-regression': LogisticRegressionWorkbench,
  svm: SvmWorkbench,
  dbscan: DbscanWorkbench,
  pca: PcaWorkbench,
} satisfies Record<AlgorithmId, unknown>

const active = computed(() => algorithmAt(section.value) ?? 'linear-regression')

async function syncSection(initial = false) {
  const anchor = window.location.hash.slice(1)
  const lab = algorithmAt(anchor)
  const target = lab || ['profile', 'account'].includes(anchor) ? anchor : 'home'
  const destination = lab ? 1 : target === 'home' ? 0 : 2
  const distance = destination - level.value
  const render = async () => {
    section.value = target
    if (lab) lastLab.value = labAnchor(lab)

    await nextTick()
    if (lab && anchor === historyAnchor(lab)) document.getElementById(target)?.scrollIntoView({ block: 'start' })
    else window.scrollTo(0, 0)
  }
  if (initial || !distance || !document.startViewTransition || matchMedia('(prefers-reduced-motion: reduce)').matches) {
    return render()
  }
  document.documentElement.dataset.direction = distance > 0 ? 'down' : 'up'
  document.startViewTransition(render)
}

const navigate = () => void syncSection()
onMounted(() => {
  void syncSection(true)
  window.addEventListener('hashchange', navigate)
})
onUnmounted(() => window.removeEventListener('hashchange', navigate))
</script>

<template>
  <div class="journey" :style="{ '--travel': -level * 100 + 'dvh' }">
  <LabBackground />
  <header class="site-bar">
    <a href="#home" class="lab-brand"><span class="brand-mark" aria-hidden="true"><i></i><i></i><i></i></span>机器学习实验台</a>
    <AccountMenu />
  </header>
  <div class="screen">
  <KeepAlive>
    <PortalPage v-if="portal" :section="section" :last-lab="lastLab" />
    <LabShell v-else :section="section" :history-link="'#' + historyAnchor(active)">
      <KeepAlive>
        <component :is="workbenches[active]" :key="active" />
      </KeepAlive>
    </LabShell>
  </KeepAlive>
  </div>
  </div>
</template>
