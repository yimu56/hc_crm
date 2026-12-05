<template>
  <section>
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="厂家编码 / 名称 / 联系人" clearable style="width:240px" @keyup.enter="load(1)" @clear="load(1)" />
      <el-select v-model="query.status" placeholder="状态" clearable style="width:110px" @change="load(1)"><el-option label="启用" :value="1" /><el-option label="禁用" :value="0" /></el-select>
      <el-button type="primary" :icon="Search" @click="load(1)">查询</el-button><el-button @click="resetQuery">重置</el-button>
      <div class="spacer"></div>
      <el-button v-if="canEdit" :icon="CollectionTag" @click="typeVisible = true">商机类型字典</el-button>
      <el-button v-if="canEdit" type="primary" :icon="Plus" @click="openEdit()">新增厂家</el-button>
    </div>
    <el-table v-loading="loading" :data="rows" max-height="calc(100vh - 330px)">
      <el-table-column prop="code" label="厂家编码" width="135" />
      <el-table-column prop="name" label="厂家名称" min-width="170" show-overflow-tooltip />
      <el-table-column prop="contactName" label="联系人" width="110" />
      <el-table-column prop="contactPhone" label="联系电话" width="140" />
      <el-table-column label="可报备商机类型" min-width="270"><template #default="{ row }"><span v-if="!row.typeIds?.length" class="muted">暂未配置</span><template v-else><el-tag v-for="id in row.typeIds.slice(0, 3)" :key="id" effect="plain" style="margin:2px 4px 2px 0">{{ typeName(id) }}</el-tag><el-tooltip v-if="row.typeIds.length > 3" :content="allTypeNames(row.typeIds)" placement="top"><el-tag type="info">+{{ row.typeIds.length - 3 }}</el-tag></el-tooltip></template></template></el-table-column>
      <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '禁用' }}</el-tag></template></el-table-column>
      <el-table-column v-if="canEdit" label="操作" width="130" fixed="right"><template #default="{ row }"><el-button link type="primary" @click="openEdit(row)">编辑 / 配置</el-button><el-button link type="danger" @click="remove(row)">删除</el-button></template></el-table-column>
      <template #empty><el-empty description="暂无厂家，请先新增厂家并配置可报备类型" /></template>
    </el-table>
    <div class="pager"><el-pagination background layout="total, sizes, prev, pager, next" :total="total" v-model:current-page="query.current" v-model:page-size="query.size" :page-sizes="[10, 20, 50, 100]" @current-change="load" @size-change="load(1)" /></div>

    <el-dialog v-model="editVisible" :title="form.id ? '编辑厂家与可报备类型' : '新增厂家'" width="650px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-row :gutter="18">
          <el-col :span="12"><el-form-item label="厂家编码"><el-input :model-value="form.code || '保存后自动生成'" disabled /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="厂家名称" prop="name"><el-input v-model="form.name" maxlength="200" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="联系人"><el-input v-model="form.contactName" maxlength="100" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="联系电话"><el-input v-model="form.contactPhone" maxlength="40" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="商机类型" prop="typeIds"><el-select v-model="form.typeIds" multiple filterable collapse-tags collapse-tags-tooltip style="width:100%" placeholder="选择该厂家可报备的商机类型"><el-option v-for="item in availableTypes" :key="item.id" :label="item.name" :value="item.id" /></el-select><div class="muted" style="font-size:12px">后续商机报备仅能从此处配置的启用类型中选择。</div></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="状态"><el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="禁用" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="备注"><el-input v-model="form.remark" type="textarea" :rows="3" maxlength="500" /></el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer><el-button @click="editVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="typeVisible" title="商机类型字典" width="780px">
      <div class="toolbar"><span class="muted">类型可复用于多个厂家；被厂家绑定的类型不可删除，可先禁用。</span><div class="spacer"></div><el-button type="primary" :icon="Plus" @click="openTypeEdit()">新增类型</el-button></div>
      <el-table v-loading="typeLoading" :data="types" max-height="430px">
        <el-table-column prop="code" label="类型编码" width="125" /><el-table-column prop="name" label="类型名称" min-width="150" /><el-table-column prop="sortOrder" label="排序" width="75" /><el-table-column prop="remark" label="备注" min-width="170" show-overflow-tooltip />
        <el-table-column label="状态" width="85"><template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '禁用' }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="125"><template #default="{ row }"><el-button link type="primary" @click="openTypeEdit(row)">编辑</el-button><el-button link type="danger" @click="removeType(row)">删除</el-button></template></el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog v-model="typeEditVisible" :title="typeForm.id ? '编辑商机类型' : '新增商机类型'" width="480px" append-to-body destroy-on-close>
      <el-form ref="typeFormRef" :model="typeForm" :rules="typeRules" label-width="90px">
        <el-form-item label="类型编码"><el-input :model-value="typeForm.code || '保存后自动生成'" disabled /></el-form-item>
        <el-form-item label="类型名称" prop="name"><el-input v-model="typeForm.name" maxlength="100" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="typeForm.sortOrder" :min="0" :max="9999" style="width:100%" /></el-form-item>
        <el-form-item label="状态"><el-switch v-model="typeForm.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="禁用" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="typeForm.remark" type="textarea" :rows="3" maxlength="255" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="typeEditVisible = false">取消</el-button><el-button type="primary" :loading="typeSaving" @click="saveType">保存</el-button></template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { CollectionTag, Plus, Search } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { authState } from '../auth'
import { http } from '../api/http'
import type { Manufacturer, OpportunityType, Page } from '../types'

const canEdit = computed(() => authState.permissions.includes('basedata:edit'))
const rows = ref<Manufacturer[]>([]), types = ref<OpportunityType[]>([]), total = ref(0), loading = ref(false), saving = ref(false), editVisible = ref(false)
const query = reactive<{ current: number; size: number; keyword: string; status?: number }>({ current: 1, size: 20, keyword: '', status: undefined })
const form = reactive<Partial<Manufacturer>>({}), formRef = ref<FormInstance>()
const rules = { name: [{ required: true, message: '请输入厂家名称', trigger: 'blur' }] }
const availableTypes = computed(() => types.value.filter(item => item.status === 1 || form.typeIds?.includes(item.id as number)))
const typeVisible = ref(false), typeLoading = ref(false), typeSaving = ref(false), typeEditVisible = ref(false), typeFormRef = ref<FormInstance>()
const typeForm = reactive<Partial<OpportunityType>>({}), typeRules = { name: [{ required: true, message: '请输入类型名称', trigger: 'blur' }] }
function typeName(id: number) { return types.value.find(item => item.id === id)?.name || `类型 ${id}` }
function allTypeNames(ids: number[]) { return ids.map(typeName).join('、') }
async function load(page?: number) { if (page) query.current = page; loading.value = true; try { const data = await http.get<Page<Manufacturer>>('/api/base-data/manufacturers', query); rows.value = data.records; total.value = data.total } finally { loading.value = false } }
async function loadTypes() { typeLoading.value = true; try { types.value = await http.get<OpportunityType[]>('/api/base-data/opportunity-types') } finally { typeLoading.value = false } }
function resetQuery() { Object.assign(query, { current: 1, keyword: '', status: undefined }); load() }
function clearForm<T extends object>(target: T) { Object.keys(target).forEach(key => delete (target as Record<string, unknown>)[key]) }
function openEdit(row?: Manufacturer) { clearForm(form); Object.assign(form, { name: '', contactName: '', contactPhone: '', status: 1, remark: '', typeIds: [] }, row || {}); form.typeIds = [...(row?.typeIds || [])]; editVisible.value = true }
async function save() { await formRef.value?.validate(); saving.value = true; try { await http.post('/api/base-data/manufacturers', form); ElMessage.success('厂家及商机类型配置已保存'); editVisible.value = false; await load() } finally { saving.value = false } }
async function remove(row: Manufacturer) { await ElMessageBox.confirm(`确认删除厂家“${row.name}”？如已配置商机类型，请先解除绑定。`, '删除确认', { type: 'warning' }); await http.delete(`/api/base-data/manufacturers/${row.id}`); ElMessage.success('厂家已删除'); await load(rows.value.length === 1 && query.current > 1 ? query.current - 1 : undefined) }
function openTypeEdit(row?: OpportunityType) { clearForm(typeForm); Object.assign(typeForm, { name: '', sortOrder: types.value.length + 1, status: 1, remark: '' }, row || {}); typeEditVisible.value = true }
async function saveType() { await typeFormRef.value?.validate(); typeSaving.value = true; try { await http.post('/api/base-data/opportunity-types', typeForm); ElMessage.success('商机类型保存成功'); typeEditVisible.value = false; await Promise.all([loadTypes(), load()]) } finally { typeSaving.value = false } }
async function removeType(row: OpportunityType) { await ElMessageBox.confirm(`确认删除商机类型“${row.name}”？`, '删除确认', { type: 'warning' }); await http.delete(`/api/base-data/opportunity-types/${row.id}`); ElMessage.success('商机类型已删除'); await Promise.all([loadTypes(), load()]) }
onMounted(async () => { await Promise.all([load(), loadTypes()]) })
</script>
