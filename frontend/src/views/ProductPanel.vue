<template>
  <section>
    <div class="toolbar">
      <el-input v-model="query.keyword" placeholder="产品编号 / 名称 / 规格型号" clearable style="width:250px" @keyup.enter="load(1)" @clear="load(1)" />
      <el-select v-model="query.category" placeholder="产品分类" clearable filterable style="width:150px" @change="load(1)">
        <el-option v-for="item in categories" :key="item.id" :label="item.name" :value="item.name" />
      </el-select>
      <el-select v-model="query.status" placeholder="状态" clearable style="width:110px" @change="load(1)">
        <el-option label="启用" :value="1" /><el-option label="禁用" :value="0" />
      </el-select>
      <el-button type="primary" :icon="Search" @click="load(1)">查询</el-button>
      <el-button @click="resetQuery">重置</el-button>
      <div class="spacer"></div>
      <el-button v-if="canEditBaseData" :icon="CollectionTag" @click="openCategories">分类管理</el-button>
      <el-button v-if="canEditProducts" type="primary" :icon="Plus" @click="openEdit()">新增产品</el-button>
    </div>

    <el-table v-loading="loading" :data="rows" max-height="calc(100vh - 330px)">
      <el-table-column prop="productNo" label="产品编号" width="130" />
      <el-table-column prop="name" label="产品名称" min-width="170" show-overflow-tooltip />
      <el-table-column prop="category" label="分类" width="110"><template #default="{ row }"><el-tag effect="plain">{{ row.category || '未分类' }}</el-tag></template></el-table-column>
      <el-table-column prop="specification" label="规格型号" min-width="140" show-overflow-tooltip />
      <el-table-column prop="unit" label="单位" width="80" />
      <el-table-column label="参考单价" width="130" align="right"><template #default="{ row }"><span class="money">¥{{ Number(row.price).toLocaleString('zh-CN', { minimumFractionDigits: 2 }) }}</span></template></el-table-column>
      <el-table-column prop="description" label="产品描述" min-width="180" show-overflow-tooltip />
      <el-table-column label="状态" width="100"><template #default="{ row }"><el-switch :model-value="row.status" :active-value="1" :inactive-value="0" :disabled="!canEditProducts || row.saving" :loading="row.saving" @change="changeStatus(row, $event)" /></template></el-table-column>
      <el-table-column v-if="canEditProducts" label="操作" width="130" fixed="right"><template #default="{ row }"><el-button link type="primary" @click="openEdit(row)">编辑</el-button><el-button link type="danger" @click="remove(row)">删除</el-button></template></el-table-column>
      <template #empty><el-empty description="暂无产品，点击右上角新增产品" /></template>
    </el-table>
    <div class="pager"><el-pagination background layout="total, sizes, prev, pager, next" :total="total" v-model:current-page="query.current" v-model:page-size="query.size" :page-sizes="[10, 20, 50, 100]" @current-change="load" @size-change="load(1)" /></div>

    <el-dialog v-model="editVisible" :title="form.id ? '编辑产品' : '新增产品'" width="720px" destroy-on-close>
      <el-form ref="formRef" :model="form" :rules="rules" label-width="92px">
        <el-row :gutter="18">
          <el-col :span="12"><el-form-item label="产品编号"><el-input :model-value="form.productNo || '保存后自动生成'" disabled /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="产品名称" prop="name"><el-input v-model="form.name" maxlength="200" placeholder="请输入产品名称" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="产品分类" prop="category"><el-select v-model="form.category" filterable style="width:100%" placeholder="请选择分类"><el-option v-for="item in availableCategories" :key="item.id" :label="item.name" :value="item.name" /></el-select></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="规格型号"><el-input v-model="form.specification" maxlength="255" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="单位" prop="unit"><el-input v-model="form.unit" maxlength="32" placeholder="如：套、台、人天" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="参考单价" prop="price"><el-input-number v-model="form.price" :min="0" :precision="2" :step="100" style="width:100%" /></el-form-item></el-col>
          <el-col :span="12"><el-form-item label="产品状态"><el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="禁用" /></el-form-item></el-col>
          <el-col :span="24"><el-form-item label="产品描述"><el-input v-model="form.description" type="textarea" :rows="3" maxlength="500" show-word-limit /></el-form-item></el-col>
        </el-row>
      </el-form>
      <template #footer><el-button @click="editVisible = false">取消</el-button><el-button type="primary" :loading="saving" @click="save">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="categoryVisible" title="产品分类管理" width="760px">
      <div class="toolbar"><span class="muted">禁用分类不会影响历史产品；已被产品使用的分类不可删除。</span><div class="spacer"></div><el-button type="primary" :icon="Plus" @click="openCategoryEdit()">新增分类</el-button></div>
      <el-table v-loading="categoryLoading" :data="categories" max-height="430px">
        <el-table-column prop="name" label="分类名称" min-width="160" />
        <el-table-column prop="sortOrder" label="排序" width="90" />
        <el-table-column prop="remark" label="备注" min-width="180" show-overflow-tooltip />
        <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '禁用' }}</el-tag></template></el-table-column>
        <el-table-column label="操作" width="130"><template #default="{ row }"><el-button link type="primary" @click="openCategoryEdit(row)">编辑</el-button><el-button link type="danger" @click="removeCategory(row)">删除</el-button></template></el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog v-model="categoryEditVisible" :title="categoryForm.id ? '编辑分类' : '新增分类'" width="480px" append-to-body destroy-on-close>
      <el-form ref="categoryFormRef" :model="categoryForm" :rules="categoryRules" label-width="90px">
        <el-form-item label="分类名称" prop="name"><el-input v-model="categoryForm.name" maxlength="100" /></el-form-item>
        <el-form-item label="排序"><el-input-number v-model="categoryForm.sortOrder" :min="0" :max="9999" style="width:100%" /></el-form-item>
        <el-form-item label="状态"><el-switch v-model="categoryForm.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="禁用" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="categoryForm.remark" type="textarea" :rows="3" maxlength="255" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="categoryEditVisible = false">取消</el-button><el-button type="primary" :loading="categorySaving" @click="saveCategory">保存</el-button></template>
    </el-dialog>
  </section>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { CollectionTag, Plus, Search } from '@element-plus/icons-vue'
import { ElMessage, ElMessageBox, type FormInstance } from 'element-plus'
import { authState } from '../auth'
import { http } from '../api/http'
import type { Page, Product, ProductCategory } from '../types'

type ProductRow = Product & { saving?: boolean }
const canEditProducts = computed(() => authState.permissions.includes('product:edit'))
const canEditBaseData = computed(() => authState.permissions.includes('basedata:edit'))
const rows = ref<ProductRow[]>([]), categories = ref<ProductCategory[]>([]), total = ref(0)
const loading = ref(false), saving = ref(false), editVisible = ref(false)
const query = reactive<{ current: number; size: number; keyword: string; category: string; status?: number }>({ current: 1, size: 20, keyword: '', category: '', status: undefined })
const empty = (): Partial<Product> => ({ name: '', category: '', specification: '', unit: '', price: 0, description: '', status: 1 })
const form = reactive<Partial<Product>>(empty()), formRef = ref<FormInstance>()
const rules = { name: [{ required: true, message: '请输入产品名称', trigger: 'blur' }], category: [{ required: true, message: '请选择产品分类', trigger: 'change' }], unit: [{ required: true, message: '请输入产品单位', trigger: 'blur' }], price: [{ required: true, message: '请输入参考单价', trigger: 'blur' }] }
const availableCategories = computed(() => categories.value.filter(item => item.status === 1 || item.name === form.category))

const categoryVisible = ref(false), categoryLoading = ref(false), categorySaving = ref(false), categoryEditVisible = ref(false)
const categoryForm = reactive<Partial<ProductCategory>>({}), categoryFormRef = ref<FormInstance>()
const categoryRules = { name: [{ required: true, message: '请输入分类名称', trigger: 'blur' }] }

async function load(page?: number) {
  if (page) query.current = page
  loading.value = true
  try { const data = await http.get<Page<Product>>('/api/products', query); rows.value = data.records; total.value = data.total } finally { loading.value = false }
}
async function loadCategories() { categoryLoading.value = true; try { categories.value = await http.get<ProductCategory[]>('/api/base-data/product-categories') } finally { categoryLoading.value = false } }
function resetQuery() { Object.assign(query, { current: 1, keyword: '', category: '', status: undefined }); load() }
function openEdit(row?: Product) { Object.assign(form, empty(), row || {}); editVisible.value = true }
async function save() {
  await formRef.value?.validate(); saving.value = true
  try { await http.post('/api/products', form); ElMessage.success('产品保存成功'); editVisible.value = false; await load() } finally { saving.value = false }
}
async function changeStatus(row: ProductRow, value: string | number | boolean) {
  row.saving = true
  try { await http.post('/api/products', { ...row, status: Number(value) }); row.status = Number(value); ElMessage.success(row.status === 1 ? '产品已启用' : '产品已禁用') } catch { await load() } finally { row.saving = false }
}
async function remove(row: Product) { await ElMessageBox.confirm(`确认删除产品“${row.name}”？被商机或报价引用的产品不可删除。`, '删除确认', { type: 'warning' }); await http.delete(`/api/products/${row.id}`); ElMessage.success('产品已删除'); await load(rows.value.length === 1 && query.current > 1 ? query.current - 1 : undefined) }
function openCategories() { categoryVisible.value = true; loadCategories() }
function openCategoryEdit(row?: ProductCategory) { Object.keys(categoryForm).forEach(key => delete (categoryForm as Record<string, unknown>)[key]); Object.assign(categoryForm, { name: '', sortOrder: categories.value.length + 1, status: 1, remark: '' }, row || {}); categoryEditVisible.value = true }
async function saveCategory() {
  await categoryFormRef.value?.validate(); categorySaving.value = true
  try { await http.post('/api/base-data/product-categories', categoryForm); ElMessage.success('分类保存成功'); categoryEditVisible.value = false; await loadCategories(); await load() } finally { categorySaving.value = false }
}
async function removeCategory(row: ProductCategory) { await ElMessageBox.confirm(`确认删除分类“${row.name}”？`, '删除确认', { type: 'warning' }); await http.delete(`/api/base-data/product-categories/${row.id}`); ElMessage.success('分类已删除'); await loadCategories() }
onMounted(async () => { await Promise.all([load(), loadCategories()]) })
</script>
