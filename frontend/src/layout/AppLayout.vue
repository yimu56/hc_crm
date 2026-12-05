<template>
  <el-container class="app-shell">
    <el-aside :width="collapsed ? '76px' : '236px'" class="app-aside">
      <div class="brand"><span class="brand-mark">HC</span><div v-if="!collapsed"><strong>HC CRM</strong><small>客户经营管理</small></div></div>
      <el-menu :default-active="$route.path" :collapse="collapsed" router class="side-menu">
        <el-menu-item index="/dashboard"><el-icon><DataAnalysis /></el-icon><span>数据概览</span></el-menu-item>
        <el-menu-item index="/leads"><el-icon><Aim /></el-icon><span>线索管理</span></el-menu-item>
        <el-menu-item index="/customers"><el-icon><OfficeBuilding /></el-icon><span>客户与联系人</span></el-menu-item>
        <el-menu-item index="/opportunities"><el-icon><TrendCharts /></el-icon><span>商机管理</span></el-menu-item>
        <el-menu-item index="/contracts"><el-icon><Document /></el-icon><span>合同管理</span></el-menu-item>
        <el-menu-item index="/payments"><el-icon><Wallet /></el-icon><span>回款与发票</span></el-menu-item>
        <el-menu-item v-if="canViewBaseData" index="/base-data"><el-icon><Setting /></el-icon><span>基础信息配置</span></el-menu-item>
        <el-menu-item v-if="isAdmin" index="/users"><el-icon><User /></el-icon><span>用户管理</span></el-menu-item>
      </el-menu>
      <div class="aside-foot" v-if="!collapsed">私有化部署 · 企业内部使用</div>
    </el-aside>
    <el-container>
      <el-header class="app-header">
        <div class="header-left"><el-button text circle @click="collapsed=!collapsed"><el-icon size="20"><Fold v-if="!collapsed" /><Expand v-else /></el-icon></el-button><div><h2>{{ $route.meta.title }}</h2><p>销售全流程协同工作台</p></div></div>
        <el-dropdown><span class="user-entry"><span class="avatar">{{ authState.nickname.slice(0,1) || '管' }}</span><span>{{ authState.nickname || '用户' }}</span><el-icon><ArrowDown /></el-icon></span><template #dropdown><el-dropdown-menu><el-dropdown-item @click="pwdVisible = true">修改密码</el-dropdown-item><el-dropdown-item @click="logout">退出登录</el-dropdown-item></el-dropdown-menu></template></el-dropdown>
      </el-header>
      <el-main class="app-main"><RouterView /></el-main>
    </el-container>

    <el-dialog v-model="pwdVisible" title="修改密码" width="420px">
      <el-form ref="pwdFormRef" :model="pwdForm" :rules="pwdRules" label-width="90px">
        <el-form-item label="当前密码" prop="oldPassword"><el-input v-model="pwdForm.oldPassword" type="password" show-password /></el-form-item>
        <el-form-item label="新密码" prop="newPassword"><el-input v-model="pwdForm.newPassword" type="password" show-password /></el-form-item>
        <el-form-item label="确认新密码" prop="confirm"><el-input v-model="pwdForm.confirm" type="password" show-password /></el-form-item>
      </el-form>
      <template #footer><el-button @click="pwdVisible = false">取消</el-button><el-button type="primary" @click="submitPassword">确定</el-button></template>
    </el-dialog>
  </el-container>
</template>
<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { DataAnalysis, Aim, OfficeBuilding, TrendCharts, Document, Wallet, Setting, User, Fold, Expand, ArrowDown } from '@element-plus/icons-vue'
import { ElMessage, type FormInstance } from 'element-plus'
import { authState, loadCurrentUser, logout, changePassword } from '../auth'
const collapsed = ref(false)
const isAdmin = computed(() => authState.permissions.includes('system:manage'))
const canViewBaseData = computed(() => authState.permissions.includes('basedata:view') || authState.permissions.includes('product:view'))
const pwdVisible = ref(false), pwdFormRef = ref<FormInstance>()
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const pwdRules = {
  oldPassword: [{ required: true, message: '请输入当前密码', trigger: 'blur' }],
  newPassword: [{ required: true, min: 8, message: '新密码至少 8 位', trigger: 'blur' }],
  confirm: [{ required: true, validator: (_: unknown, v: string, cb: (e?: Error) => void) => v === pwdForm.newPassword ? cb() : cb(new Error('两次输入的密码不一致')), trigger: 'blur' }]
}
async function submitPassword() {
  await pwdFormRef.value?.validate()
  await changePassword(pwdForm.oldPassword, pwdForm.newPassword)
  ElMessage.success('密码修改成功，请重新登录')
  pwdVisible.value = false
  localStorage.removeItem('crm_token')
  localStorage.removeItem('crm_nickname')
  location.href = '/login'
}
onMounted(() => loadCurrentUser().catch(() => undefined))
</script>
