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
      </el-menu>
      <div class="aside-foot" v-if="!collapsed">私有化部署 · 企业内部使用</div>
    </el-aside>
    <el-container>
      <el-header class="app-header">
        <div class="header-left"><el-button text circle @click="collapsed=!collapsed"><el-icon size="20"><Fold v-if="!collapsed" /><Expand v-else /></el-icon></el-button><div><h2>{{ $route.meta.title }}</h2><p>销售全流程协同工作台</p></div></div>
        <el-dropdown><span class="user-entry"><span class="avatar">{{ authState.nickname.slice(0,1) || '管' }}</span><span>{{ authState.nickname || '用户' }}</span><el-icon><ArrowDown /></el-icon></span><template #dropdown><el-dropdown-menu><el-dropdown-item @click="logout">退出登录</el-dropdown-item></el-dropdown-menu></template></el-dropdown>
      </el-header>
      <el-main class="app-main"><RouterView /></el-main>
    </el-container>
  </el-container>
</template>
<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { DataAnalysis, Aim, OfficeBuilding, TrendCharts, Document, Wallet, Fold, Expand, ArrowDown } from '@element-plus/icons-vue'
import { authState, loadCurrentUser, logout } from '../auth'
const collapsed = ref(false)
onMounted(() => loadCurrentUser().catch(() => undefined))
</script>
