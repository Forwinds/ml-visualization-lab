export const algorithms = [
  { id: 'linear-regression', title: '一元线性回归', metric: '均方误差', group: '有监督学习', icon: 'plot' },
  { id: 'knn', title: 'KNN 分类', metric: '平均得票率', percent: true, group: '有监督学习', icon: 'clusters' },
  { id: 'decision-tree', title: '决策树分类', metric: '样本准确率', percent: true, group: '有监督学习', icon: 'tree' },
  { id: 'logistic-regression', title: '逻辑回归分类', metric: '交叉熵损失', group: '有监督学习', icon: 'plot' },
  { id: 'svm', title: 'SVM 支持向量机', metric: '优化目标值', group: '有监督学习', icon: 'plot' },
  { id: 'k-means', title: 'K-means 聚类', metric: '簇内平方和', group: '无监督学习', icon: 'clusters' },
  { id: 'dbscan', title: 'DBSCAN 密度聚类', metric: '簇数', group: '无监督学习', icon: 'clusters' },
  { id: 'pca', title: 'PCA 主成分分析', metric: '第一主成分解释方差比', percent: true, group: '无监督学习', icon: 'plot' },
  { id: 'label-propagation', title: '标签传播', metric: '标签覆盖率', percent: true, group: '半监督学习', icon: 'clusters' },
] as const satisfies readonly {
  id: string
  title: string
  metric: string
  percent?: boolean
  group: string
  icon: 'plot' | 'clusters' | 'tree'
}[]

export type AlgorithmId = typeof algorithms[number]['id']

export const groups = [...new Set(algorithms.map(item => item.group))].map(title => ({
  title,
  items: algorithms.filter(item => item.group === title),
}))

// Keep existing bookmarks for the original linear regression workbench.
export function labAnchor(id: string) {
  return id === 'linear-regression' ? 'workbench' : id
}

export function historyAnchor(id: string) {
  return id === 'linear-regression' ? 'history' : id + '-history'
}

export function algorithmAt(anchor: string) {
  return algorithms.find(({ id }) => anchor === labAnchor(id) || anchor === historyAnchor(id))?.id
}
