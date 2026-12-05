<template>
  <section>
    <el-alert type="info" :closable="false" show-icon title="阶段编码保存后不可修改；下一阶段留空表示不限制流转，赢单和输单为系统终态。" style="margin-bottom:18px" />
    <div class="toolbar"><span class="muted">赢率用于新商机及阶段变更，预计周期用于后续商机时效分析。</span><div class="spacer"></div><el-button v-if="canEdit" type="primary" :icon="Plus" @click="openEdit()">新增阶段</el-button></div>
    <el-table v-loading="loading" :data="rows" row-key="configKey" max-height="calc(100vh - 380px)">
      <el-table-column prop="sortOrder" label="顺序" width="75" />
      <el-table-column prop="configKey" label="阶段编码" width="150" />
      <el-table-column prop="configValue" label="阶段名称" min-width="150"><template #default="{ row }"><strong>{{ row.configValue }}</strong><el-tag v-if="isTerminal(row)" size="small" effect="plain" style="margin-left:8px">终态</el-tag></template></el-table-column>
      <el-table-column label="基础赢率" width="150"><template #default="{ row }"><el-progress :percentage="winRate(row)" :stroke-width="8" style="width:120px" /></template></el-table-column>
      <el-table-column label="预计周期" width="110"><template #default="{ row }">{{ row.durationDays ?? 0 }} 天</template></el-table-column>
      <el-table-column label="允许流转至" min-width="240"><template #default="{ row }"><span v-if="!nextCodes(row).length" class="muted">不限制</span><template v-else><el-tag v-for="code in nextCodes(row)" :key="code" effect="plain" style="margin:2px 4px 2px 0">{{ stageName(code) }}</el-tag></template></template></el-table-column>
      <el-table-column label="状态" width="100"><template #default="{ row }"><el-switch :model-value="row.status" :active-value="1" :inactive-value="0" :disabled="!canEdit || isTerminal(row) || row.saving" :loading="row.saving" @change="changeStatus(row, $event)" /></template></el-table-column>
      <el-table-column v-if="canEdit" label="操作" width="80" fixed="right"><template #default="{ row }"><el-button link type="primary" @click="openEdit(row)">编辑</el-button></template></el-table-column>
    </el-table>

    <el-dialog v-model="editVisible" :title="form.id ? '编辑商机阶段' : '新增商机阶段'" width="620px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="18">
          <el-col :span="12"><el-form-item label="阶段编码" prop="configKey"><el-input v-model="form.configKey" :disabled="!!form.id" placeholder="如：DISCOVERY" @input="form.configKey = form.configKey.toUpperCase()" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="阶段名称" prop="configValue"><el-input v-model="form.configValue" maxlength="255" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="基础赢率" prop="winRate"><el-input-number v-model="form.winRate" :min="0" :max="100" :precision="0" style="width:100%" /><span class="muted">%</span></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="预计周期" prop="durationDays"><el-input-number v-model="form.durationDays" :min="0" :max="3650" :precision="0" style="width:100%" /><span class="muted">天</span></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="显示顺序" prop="sortOrder"><el-input-number v-model="form.sortOrder" :min="1" :max="9999" :precision="0" style="width:100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="状态"><el-switch v-model="form.status" :active-value="1" :inactive-value="0" :disabled="isTerminal(form)" active-text="启用" inactive-text="禁用" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="下一阶段"><el-select v-model="form.nextCodes" multiple collapse-tags collapse-tags-tooltip :disabled="isTerminal(form)" style="width:100%" placeholder="留空表示不限制流转"><el-option v-for="item in nextOptions" :key="item.configKey" :label="`${item.configValue}（${item.configKey}）`" :value="item.configKey" /></el-select></el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer><el-button @click="editVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage, type FormInstance } from 'element-plus'
import { authState } from '../auth'
import { http } from '../api/http'
import type { OptionModel } from '../types'

type StageRow = OptionModel & { saving?: boolean }
interface StageForm { id?: number; configKey: string; configValue: string; winRate: number; durationDays: number; sortOrder: number; status: number; nextCodes: string[] }
const canEdit = computed(() => authState.permissions.includes('basedata:edit'))
const rows = ref<StageRow[]>([]), loading = ref(false), saving = ref(false), editVisible = ref(false), formRef = ref<FormInstance>()
const form = reactive<StageForm>({ configKey: '', configValue: '', winRate: 0, durationDays: 0, sortOrder: 1, status: 1, nextCodes: [] })
const rules = { configKey: [{ required: true, pattern: /^[A-Z][A-Z0-9_]{1,31}$/, message: '编码需为 2-32 位大写字母、数字或下划线，且以字母开头', trigger: 'blur' }], configValue: [{ required: true, message: '请输入阶段名称', trigger: 'blur' }], winRate: [{ required: true, message: '请设置基础赢率', trigger: 'blur' }], sortOrder: [{ required: true, message: '请设置显示顺序', trigger: 'blur' }] }
const nextOptions = computed(() => rows.value.filter(item => item.configKey !== form.configKey))
function isTerminal(row: Pick<OptionModel, 'configKey'>) { return ['WON', 'LOST'].includes(row.configKey) }
function winRate(row: OptionModel) { return Math.min(100, Math.max(0, Number(row.extra) || 0)) }
function nextCodes(row: OptionModel) { return row.nextCodes?.split(',').map(item => item.trim()).filter(Boolean) || [] }
function stageName(code: string) { const item = rows.value.find(row => row.configKey === code); return item ? `${item.configValue}（${code}）` : code }
async function load() { loading.value = true; try { rows.value = await http.get<OptionModel[]>('/api/base-data/stages') } finally { loading.value = false } }
function openEdit(row?: OptionModel) {
  Object.assign(form, row ? { ...row, winRate: winRate(row), durationDays: row.durationDays ?? 0, sortOrder: row.sortOrder ?? 1, status: row.status ?? 1, nextCodes: nextCodes(row) } : { id: undefined, configKey: '', configValue: '', winRate: 0, durationDays: 0, sortOrder: Math.max(0, ...rows.value.map(item => item.sortOrder || 0)) + 1, status: 1, nextCodes: [] })
  if (isTerminal(form)) form.nextCodes = []
  editVisible.value = true
}
async function save() { await formRef.value?.validate(); saving.value = true; try { await http.post('/api/base-data/stages', { ...form, nextCodes: form.nextCodes.join(',') }); ElMessage.success('商机阶段保存成功'); editVisible.value = false; await load() } finally { saving.value = false } }
async function changeStatus(row: StageRow, value: string | number | boolean) { row.saving = true; try { const status = Number(value); await http.post('/api/base-data/stages/status', { id: row.id, status }); row.status = status; ElMessage.success(status === 1 ? '阶段已启用' : '阶段已禁用') } finally { row.saving = false } }
onMounted(load)
</script>
