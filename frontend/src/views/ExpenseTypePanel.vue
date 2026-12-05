<template>
  <section>
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="类型编码 / 名称" clearable style="width:220px" @keyup.enter="load" @clear="load" />
      <el-select v-model="query.direction" placeholder="收支分类" clearable style="width:130px" @change="load"><el-option label="收入" value="INCOME" /><el-option label="支出" value="EXPENSE" /></el-select>
      <el-select v-model="query.status" placeholder="状态" clearable style="width:110px" @change="load"><el-option label="启用" :value="1" /><el-option label="禁用" :value="0" /></el-select>
      <el-button type="primary" :icon="Search" @click="load">查询</el-button><el-button @click="resetQuery">重置</el-button>
      <div class="spacer"></div><el-button v-if="canEdit" type="primary" :icon="Plus" @click="openEdit()">新增费用类型</el-button>
    </div>
    <el-table v-loading="loading" :data="rows" max-height="calc(100vh - 330px)">
      <el-table-column prop="code" label="类型编码" width="140" />
      <el-table-column prop="name" label="类型名称" min-width="170" />
      <el-table-column label="收支分类" width="110"><template #default="{ row }"><el-tag :type="row.direction === 'INCOME' ? 'success' : 'warning'" effect="plain">{{ row.direction === 'INCOME' ? '收入' : '支出' }}</el-tag></template></el-table-column>
      <el-table-column prop="sortOrder" label="排序" width="85" />
      <el-table-column prop="remark" label="备注" min-width="220" show-overflow-tooltip />
      <el-table-column label="状态" width="100"><template #default="{ row }"><el-switch :model-value="row.status" :active-value="1" :inactive-value="0" :disabled="!canEdit || row.saving" :loading="row.saving" @change="changeStatus(row, $event)" /></template></el-table-column>
      <el-table-column prop="updatedAt" label="更新时间" width="165" />
      <el-table-column v-if="canEdit" label="操作" width="130" fixed="right"><template #default="{ row }"><el-button link type="primary" @click="openEdit(row)">编辑</el-button><el-button link type="danger" @click="remove(row)">删除</el-button></template></el-table-column>
      <template #empty><el-empty description="暂无费用类型" /></template>
    </el-table>

    <el-dialog v-model="editVisible" :title="form.id ? '编辑费用类型' : '新增费用类型'" width="520px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="类型编码"><el-input :model-value="form.code || '保存后自动生成'" disabled /></el-form-item>
        <el-form-item label="类型名称" prop="name"><el-input v-model="form.name" maxlength="100" placeholder="如：差旅费、技术服务收入" /></el-form-item>
        <el-form-item label="收支分类" prop="direction"><el-radio-group v-model="form.direction"><el-radio-button value="INCOME">收入</el-radio-button><el-radio-button value="EXPENSE">支出</el-radio-button></el-radio-group></el-form-item>
        <el-form-item label="显示顺序"><el-input-number v-model="form.sortOrder" :min="0" :max="9999" :precision="0" style="width:100%" /></el-form-item>
        <el-form-item label="状态"><el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="禁用" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="3" maxlength="255" show-word-limit /></el-form-item>
      </el-form>
      <template #footer><el-button @click="editVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { Plus, Search } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { authState } from '../auth'
import { http } from '../api/http'
import type { ExpenseType } from '../types'

type ExpenseRow = ExpenseType & { saving?: boolean }
const canEdit = computed(() => authState.permissions.includes('basedata:edit'))
const rows = ref<ExpenseRow[]>([]), loading = ref(false), saving = ref(false), editVisible = ref(false), formRef = ref<FormInstance>()
const query = reactive<{ keyword: string; direction?: 'INCOME' | 'EXPENSE'; status?: number }>({ keyword: '', direction: undefined, status: undefined })
const form = reactive<Partial<ExpenseType>>({ name: '', direction: 'EXPENSE', status: 1, sortOrder: 0, remark: '' })
const rules = { name: [{ required: true, message: '请输入类型名称', trigger: 'blur' }], direction: [{ required: true, message: '请选择收支分类', trigger: 'change' }] }
async function load() { loading.value = true; try { rows.value = await http.get<ExpenseType[]>('/api/base-data/expense-types', query) } finally { loading.value = false } }
function resetQuery() { Object.assign(query, { keyword: '', direction: undefined, status: undefined }); load() }
function openEdit(row?: ExpenseType) { Object.keys(form).forEach(key => delete (form as Record<string, unknown>)[key]); Object.assign(form, { name: '', direction: 'EXPENSE', status: 1, sortOrder: rows.value.length + 1, remark: '' }, row || {}); editVisible.value = true }
async function save() { await formRef.value?.validate(); saving.value = true; try { await http.post('/api/base-data/expense-types', form); ElMessage.success('费用类型保存成功'); editVisible.value = false; await load() } finally { saving.value = false } }
async function changeStatus(row: ExpenseRow, value: string | number | boolean) { row.saving = true; try { await http.post('/api/base-data/expense-types', { ...row, status: Number(value) }); row.status = Number(value); ElMessage.success(row.status === 1 ? '类型已启用' : '类型已禁用') } catch { await load() } finally { row.saving = false } }
async function remove(row: ExpenseType) { await ElMessageBox.confirm(`确认删除费用类型“${row.name}”？后续业务引用后将只能禁用。`, '删除确认', { type: 'warning' }); await http.delete(`/api/base-data/expense-types/${row.id}`); ElMessage.success('费用类型已删除'); await load() }
onMounted(load)
</script>
