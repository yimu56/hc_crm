<template>
  <div class="page-card">
    <div class="toolbar"><div class="spacer"></div><el-button type="primary" :icon="Plus" @click="openEdit()">新增用户</el-button></div>
    <el-table v-loading="loading" :data="rows" max-height="calc(100vh - 300px)">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" label="用户名" min-width="140" />
      <el-table-column prop="nickname" label="昵称" min-width="140" />
      <el-table-column label="状态" width="90"><template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'">{{ row.status === 1 ? '启用' : '停用' }}</el-tag></template></el-table-column>
      <el-table-column label="直属上级" width="130"><template #default="{ row }">{{ userLabel(row.parentId) }}</template></el-table-column>
      <el-table-column prop="createdAt" label="创建时间" width="170" />
      <el-table-column label="操作" width="180" fixed="right"><template #default="{ row }"><el-button link type="primary" @click="openEdit(row)">编辑</el-button><el-button link type="primary" @click="openAssign(row)">分配角色</el-button></template></el-table-column>
    </el-table>

    <el-dialog v-model="editVisible" :title="form.id ? '编辑用户' : '新增用户'" width="520px">
      <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
        <el-form-item label="用户名" prop="username"><el-input v-model="form.username" :disabled="!!form.id" /></el-form-item>
        <el-form-item label="昵称" prop="nickname"><el-input v-model="form.nickname" /></el-form-item>
        <el-form-item v-if="!form.id" label="初始密码" prop="password"><el-input v-model="form.password" type="password" show-password /></el-form-item>
        <el-form-item label="直属上级"><el-select v-model="form.parentId" clearable placeholder="可选，用于团队数据范围" style="width:100%"><el-option v-for="u in users" :key="u.id" :label="u.nickname" :value="u.id" /></el-select></el-form-item>
        <el-form-item label="状态"><el-switch v-model="form.status" :active-value="1" :inactive-value="0" active-text="启用" inactive-text="停用" /></el-form-item>
      </el-form>
      <template #footer><el-button @click="editVisible = false">取消</el-button><el-button type="primary" @click="save">保存</el-button></template>
    </el-dialog>

    <el-dialog v-model="assignVisible" :title="`分配角色 · ${current?.nickname || ''}`" width="420px">
      <el-select v-model="roleId" placeholder="选择角色" style="width:100%"><el-option v-for="r in roles" :key="r.id" :label="`${r.name}（${r.dataScope}）`" :value="r.id" /></el-select>
      <template #footer><el-button @click="assignVisible = false">取消</el-button><el-button type="primary" @click="assignRole">分配</el-button></template>
    </el-dialog>
  </div>
</template>
<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { Plus } from '@element-plus/icons-vue'
import { ElMessage, type FormInstance } from 'element-plus'
import { http } from '../api/http'
import type { SysRole, SysUser, UserModel } from '../types'
const rows = ref<SysUser[]>([]), users = ref<UserModel[]>([]), roles = ref<SysRole[]>([]), loading = ref(false)
const editVisible = ref(false), assignVisible = ref(false), formRef = ref<FormInstance>(), current = ref<SysUser>(), roleId = ref<number>()
const empty = () => ({ username: '', nickname: '', password: '', status: 1, parentId: undefined })
const form = reactive<any>(empty())
const rules = {
  username: [{ required: true, message: '请输入用户名', trigger: 'blur' }],
  nickname: [{ required: true, message: '请输入昵称', trigger: 'blur' }],
  password: [{ required: true, min: 8, message: '初始密码至少 8 位', trigger: 'blur' }]
}
function userLabel(id?: number) { return users.value.find(u => u.id === id)?.nickname || '-' }
async function load() { loading.value = true; try { rows.value = await http.get<SysUser[]>('/api/system/users/full') } finally { loading.value = false } }
function openEdit(row?: SysUser) { Object.assign(form, empty(), row || {}); editVisible.value = true }
async function save() { await formRef.value?.validate(); await http.post('/api/system/users', form); ElMessage.success('保存成功'); editVisible.value = false; load() }
function openAssign(row: SysUser) { current.value = row; roleId.value = undefined; assignVisible.value = true }
async function assignRole() { if (!roleId.value) return ElMessage.warning('请选择角色'); await http.post(`/api/system/users/${current.value?.id}/roles/${roleId.value}`); ElMessage.success('角色已分配'); assignVisible.value = false }
onMounted(async () => { load(); users.value = await http.get<UserModel[]>('/api/system/users'); roles.value = await http.get<SysRole[]>('/api/system/roles') })
</script>
