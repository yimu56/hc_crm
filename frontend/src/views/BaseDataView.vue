<template>
  <div class="page-card base-data-card">
    <el-tabs v-model="activeTab" @tab-change="changeTab">
      <el-tab-pane v-if="canViewProducts" label="产品信息" name="products" lazy>
        <ProductPanel />
      </el-tab-pane>
      <el-tab-pane v-if="canViewBaseData" label="商机阶段" name="stages" lazy>
        <SalesStagePanel />
      </el-tab-pane>
      <el-tab-pane v-if="canViewBaseData" label="厂家-商机类型" name="manufacturers" lazy>
        <ManufacturerPanel />
      </el-tab-pane>
      <el-tab-pane v-if="canViewBaseData" label="费用类型" name="expenses" lazy>
        <ExpenseTypePanel />
      </el-tab-pane>
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { authState } from '../auth'
import ProductPanel from './ProductPanel.vue'
import SalesStagePanel from './SalesStagePanel.vue'
import ManufacturerPanel from './ManufacturerPanel.vue'
import ExpenseTypePanel from './ExpenseTypePanel.vue'

const route = useRoute()
const router = useRouter()
const canViewProducts = computed(() => authState.permissions.includes('product:view'))
const canViewBaseData = computed(() => authState.permissions.includes('basedata:view'))
const validTabs = ['products', 'stages', 'manufacturers', 'expenses']
const requestedTab = typeof route.query.tab === 'string' ? route.query.tab : ''
const activeTab = ref(validTabs.includes(requestedTab) ? requestedTab : 'products')

function available(tab: string) {
  return tab === 'products' ? canViewProducts.value : canViewBaseData.value
}
function changeTab(tab: string | number) {
  router.replace({ query: { ...route.query, tab: String(tab) } })
}
watch(() => authState.permissions, () => {
  if (!available(activeTab.value)) activeTab.value = canViewProducts.value ? 'products' : 'stages'
}, { deep: true })
</script>

<style scoped>
.base-data-card :deep(.el-tabs__header) { margin-bottom: 22px; }
.base-data-card :deep(.el-tabs__item) { font-size: 15px; }
</style>
