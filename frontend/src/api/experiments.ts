import { checkSession, csrfHeaders } from './session'

export interface SamplePoint {
  x: number
  y: number
}

export interface RegressionLine {
  slope: number
  intercept: number
}

export interface StepResult {
  line: RegressionLine
  previousMse: number
  mse: number
}

export interface ExperimentSnapshot {
  points: SamplePoint[]
  line: RegressionLine
  previousLine: RegressionLine
  step: number
  mse: number
  previousMse: number
}

export interface ExperimentSummary {
  id: number
  createdAt: string
  step: number
  mse: number
}

export interface SavedExperiment {
  summary: ExperimentSummary
  snapshot: ExperimentSnapshot
}

async function requestStep<T>(algorithm: string, payload: unknown, validationMessage: string): Promise<T> {
  const response = await fetch(`/api/experiments/${algorithm}/step`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
    signal: AbortSignal.timeout(10_000),
  })

  if (response.status === 400) {
    throw new Error(validationMessage)
  }
  if (response.status === 503) {
    throw new Error('Python 算法服务暂时不可用，请启动 Flask 后重试。')
  }
  if (response.status === 502) {
    throw new Error('Python 算法服务未能完成这一步，请查看 Flask 日志。')
  }
  if (!response.ok) {
    throw new Error('请求失败，请确认 Spring Boot 已启动。')
  }

  return response.json()
}

export function fitOneStep(points: SamplePoint[], line: RegressionLine) {
  return requestStep<StepResult>('linear-regression', { points, line }, '后端拒绝了这组点或直线参数。')
}

async function requestHistory<T>(path = '', options?: RequestInit, base = '/api/experiments'): Promise<T> {
  const response = await fetch(base + path, {
    ...options,
    headers: { ...options?.headers, ...(options?.method ? csrfHeaders() : {}) },
    cache: 'no-store',
    signal: AbortSignal.timeout(10_000),
  })
  if (response.status === 401 || response.status === 403) {
    await checkSession()
    throw new Error('请检查登录状态后重试。')
  }
  if (response.status === 404) throw new Error('找不到这条实验记录。')
  if (response.status === 400) throw new Error('这次实验的记录格式有误，请重试。')
  if (!response.ok) throw new Error('实验记录服务暂时不可用，请检查 Spring Boot 和 MySQL。')
  if (response.status === 204) return undefined as T
  return response.json()
}

export interface PrivateExperiment {
  id: number
  createdAt: string
  step: number
  metricValue: number
}

export function personalPage(algorithm: string, page: number) {
  return requestHistory<{ records: PrivateExperiment[]; total: number }>(`/${algorithm}?page=${page}`, undefined, '/api/me/experiments')
}

export function deletePersonal(algorithm: string, id: number) {
  return requestHistory<void>(`/${algorithm}/${id}`, { method: 'DELETE' }, '/api/me/experiments')
}

export function saveExperiment(snapshot: ExperimentSnapshot, editId: number | null = null) {
  return requestHistory<ExperimentSummary>('' + (editId === null ? '' : '/'+editId), {
    method: editId === null ? 'POST' : 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(snapshot),
  })
}

export function listExperiments(scope: 'public' | 'mine' = 'public') {
  return requestHistory<ExperimentSummary[]>('?scope=' + scope)
}

export function getExperiment(id: number) {
  return requestHistory<SavedExperiment>(`/${id}`)
}

export interface ClusterStep {
  centers: SamplePoint[]
  assignments: number[]
  inertia: number
  converged: boolean
}

export interface ClusterSnapshot extends ClusterStep {
  points: SamplePoint[]
  previousCenters: SamplePoint[]
  step: number
}

export interface ClusterSummary {
  id: number
  createdAt: string
  step: number
  inertia: number
}

export function clusterOneStep(points: SamplePoint[], centers: SamplePoint[]) {
  return requestStep<ClusterStep>('k-means', { points, centers }, '检查样本点和簇中心后再试。')
}

export function saveClusterExperiment(snapshot: ClusterSnapshot, editId: number | null = null) {
  return requestHistory<ClusterSummary>('/k-means' + (editId === null ? '' : '/'+editId), {
    method: editId === null ? 'POST' : 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(snapshot),
  })
}

export function listClusterExperiments(scope: 'public' | 'mine' = 'public') {
  return requestHistory<ClusterSummary[]>('/k-means' + '?scope=' + scope)
}

export function getClusterExperiment(id: number) {
  return requestHistory<{ summary: ClusterSummary; snapshot: ClusterSnapshot }>(`/k-means/${id}`)
}

export interface KnnSample {
  point: SamplePoint
  label: number
}

export interface KnnRequest {
  samples: KnnSample[]
  queries: SamplePoint[]
  classCount: number
  k: number
}

export interface KnnResult {
  neighbors: number[]
  votes: number[]
  prediction: number
}

export interface KnnSnapshot {
  request: KnnRequest
  result: { predictions: KnnResult[] }
  step: number
}

interface LegacyKnnSnapshot {
  request: { samples: KnnSample[]; query: SamplePoint; k: number; classCount?: number }
  result: KnnResult
  step: number
}

export interface KnnSummary {
  id: number
  createdAt: string
  step: number
  voteShare: number
}

export function classifyKnn(request: KnnRequest) {
  return requestStep<KnnSnapshot['result']>('knn', request, '请检查样本类别、待分类点和 K 值。')
}

export function saveKnnExperiment(snapshot: KnnSnapshot, editId: number | null = null) {
  return requestHistory<KnnSummary>('/knn' + (editId === null ? '' : '/'+editId), {
    method: editId === null ? 'POST' : 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(snapshot),
  })
}

export function listKnnExperiments(scope: 'public' | 'mine' = 'public') {
  return requestHistory<KnnSummary[]>('/knn' + '?scope=' + scope)
}

export async function getKnnExperiment(id: number): Promise<{ summary: KnnSummary; snapshot: KnnSnapshot }> {
  const { summary, snapshot } = await requestHistory<{ summary: KnnSummary; snapshot: KnnSnapshot | LegacyKnnSnapshot }>(`/knn/${id}`)
  const { request, result, step } = snapshot
  if ('queries' in request && 'predictions' in result) {
    return { summary, snapshot: { request: { ...request, classCount: request.classCount ?? 3 }, result, step } }
  }
  if ('query' in request && 'neighbors' in result) {
    const { samples, query, k, classCount = 3 } = request
    return { summary, snapshot: { request: { samples, queries: [query], k, classCount }, result: { predictions: [result] }, step } }
  }
  throw new Error('KNN 实验记录的待分类点与结果格式不匹配。')
}

export interface PropagationPoint {
  point: SamplePoint
  label: number | null
}

export interface PropagationScore {
  values: number[]
}

export interface PropagationRequest {
  points: PropagationPoint[]
  k: number
  classCount: number
  scores?: PropagationScore[] | null
}

export interface PropagationResult {
  scores: PropagationScore[]
  neighbors: number[][]
  converged: boolean
}

export interface PropagationSnapshot {
  request: PropagationRequest
  result: PropagationResult
  step: number
}

export interface PropagationSummary {
  id: number
  createdAt: string
  step: number
  coverage: number
}

export function propagateOneStep(request: PropagationRequest) {
  return requestStep<PropagationResult>('label-propagation', request, '请检查初始标签、样本数和 K 值。')
}

export function savePropagationExperiment(snapshot: PropagationSnapshot, editId: number | null = null) {
  return requestHistory<PropagationSummary>('/label-propagation' + (editId === null ? '' : '/'+editId), {
    method: editId === null ? 'POST' : 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(snapshot),
  })
}

export function listPropagationExperiments(scope: 'public' | 'mine' = 'public') {
  return requestHistory<PropagationSummary[]>('/label-propagation' + '?scope=' + scope)
}

export function getPropagationExperiment(id: number) {
  return requestHistory<{ summary: PropagationSummary; snapshot: PropagationSnapshot }>(`/label-propagation/${id}`)
}

export interface DecisionTreeSample {
  point: SamplePoint
  label: number
}

export interface DecisionTreeRequest {
  samples: DecisionTreeSample[]
  step: number
}

export interface DecisionTreeRegion {
  id: number
  minX: number
  maxX: number
  minY: number
  maxY: number
  aCount: number
  bCount: number
  impurity: number
}

export interface DecisionTreeCut {
  axis: 'x' | 'y'
  threshold: number
  start: number
  end: number
  before: number
  after: number
}

export interface DecisionTreeResult {
  regions: DecisionTreeRegion[]
  cuts: DecisionTreeCut[]
  finished: boolean
  accuracy: number
}

export interface DecisionTreeSummary {
  id: number
  createdAt: string
  step: number
  accuracy: number
}

export function splitDecisionTree(request: DecisionTreeRequest) {
  return requestStep<DecisionTreeResult>('decision-tree', request, '请检查样本点和分裂步数。')
}

export function saveDecisionTreeExperiment(request: DecisionTreeRequest, editId: number | null = null) {
  return requestHistory<DecisionTreeSummary>('/decision-tree' + (editId === null ? '' : '/'+editId), {
    method: editId === null ? 'POST' : 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  })
}

export function listDecisionTreeExperiments(scope: 'public' | 'mine' = 'public') {
  return requestHistory<DecisionTreeSummary[]>('/decision-tree' + '?scope=' + scope)
}

export function getDecisionTreeExperiment(id: number) {
  return requestHistory<{ summary: DecisionTreeSummary; snapshot: { request: DecisionTreeRequest; result: DecisionTreeResult } }>(`/decision-tree/${id}`)
}

export interface LogisticRegressionRequest {
  samples: KnnSample[]
  step: number
}

export interface LogisticRegressionModel {
  wx: number
  wy: number
  bias: number
}

export interface LogisticRegressionResult {
  model: LogisticRegressionModel
  previousModel: LogisticRegressionModel
  loss: number
  previousLoss: number
  accuracy: number
}

export interface LogisticRegressionSummary {
  id: number
  createdAt: string
  step: number
  loss: number
}

export interface LogisticRegressionSnapshot {
  request: LogisticRegressionRequest
  result: LogisticRegressionResult
}

export function trainLogisticRegression(request: LogisticRegressionRequest) {
  return requestStep<LogisticRegressionResult>('logistic-regression', request, '请检查 A、B 类样本和训练步数。')
}

export function saveLogisticRegressionExperiment(request: LogisticRegressionRequest, editId: number | null = null) {
  return requestHistory<LogisticRegressionSummary>('/logistic-regression' + (editId === null ? '' : '/'+editId), {
    method: editId === null ? 'POST' : 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  })
}

export function listLogisticRegressionExperiments(scope: 'public' | 'mine' = 'public') {
  return requestHistory<LogisticRegressionSummary[]>('/logistic-regression' + '?scope=' + scope)
}

export function getLogisticRegressionExperiment(id: number) {
  return requestHistory<{ summary: LogisticRegressionSummary; snapshot: LogisticRegressionSnapshot }>(`/logistic-regression/${id}`)
}

export type VisualAlgorithm = keyof VisualResults
export interface VisualRun {
  samples: { point: SamplePoint; label: number | null }[]
  step: number
  penalty?: number
  epsilon?: number
  minPoints?: number
}

interface VisualStage { step: number; metric: number; finished: boolean }
export interface SvmResult extends VisualStage {
  model: LogisticRegressionModel
  scores: number[]
  margins: number[]
}
export interface DbscanResult extends VisualStage {
  clusters: (number | null)[]
  kinds: ('unvisited' | 'noise' | 'core' | 'border')[]
  neighbors: number[][]
  frontier: number[]
  current: number
}
export interface PcaResult extends VisualStage {
  mean: SamplePoint
  axis: SamplePoint
  covariance: { xx: number; xy: number; yy: number }
  coordinates: number[]
  degenerate: boolean
}
export interface VisualResults {
  svm: SvmResult
  dbscan: DbscanResult
  pca: PcaResult
}
export interface VisualSummary { id: number; createdAt: string; step: number; metricValue: number }
export interface VisualSnapshot<A extends VisualAlgorithm> { request: VisualRun; result: VisualResults[A] }

export function stepVisualExperiment<A extends VisualAlgorithm>(algorithm: A, run: VisualRun) {
  return requestStep<VisualResults[A]>(algorithm, run, '请检查样本和参数。')
}

export function saveVisualExperiment(algorithm: VisualAlgorithm, run: VisualRun, editId: number | null = null) {
  return requestHistory<VisualSummary>(`/${algorithm}` + (editId === null ? '' : '/'+editId), {
    method: editId === null ? 'POST' : 'PUT', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(run),
  })
}

export function listVisualExperiments(algorithm: VisualAlgorithm, scope: 'public' | 'mine' = 'public') {
  return requestHistory<VisualSummary[]>(`/${algorithm}` + '?scope=' + scope)
}

export function getVisualExperiment<A extends VisualAlgorithm>(algorithm: A, id: number) {
  return requestHistory<{ summary: VisualSummary; snapshot: VisualSnapshot<A> }>(`/${algorithm}/${id}`)
}
