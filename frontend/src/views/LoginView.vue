<template>
  <div class="login-page">
    <section class="login-intro"><span class="login-badge">PRIVATE BUSINESS WORKSPACE</span><h1>让每一次客户互动<br>都转化为增长动能</h1><p>覆盖线索、客户、商机、合同与回款的完整业务闭环。以清晰的流程、可靠的数据和开放的接口支撑销售协同。</p></section>
    <section class="login-panel"><div class="login-box"><h2>欢迎登录</h2><p>HC CRM 客户经营管理工作台</p><el-form ref="formRef" :model="form" :rules="rules" size="large" @keyup.enter="submit"><el-form-item prop="username"><el-input v-model="form.username" placeholder="用户名" :prefix-icon="User" /></el-form-item><el-form-item prop="password"><el-input v-model="form.password" type="password" show-password placeholder="密码" :prefix-icon="Lock" /></el-form-item><el-button type="primary" :loading="loading" @click="submit">登录工作台</el-button></el-form><div class="login-hint">首次部署账号信息见项目部署文档。<br>部署后请及时修改默认凭据与接口令牌。</div></div></section>
  </div>
</template>
<script setup lang="ts">
import { reactive, ref } from 'vue'
import { User, Lock } from '@element-plus/icons-vue'
import { ElMessage, type FormInstance } from 'element-plus'
import { useRouter } from 'vue-router'
import { http } from '../api/http'
const router=useRouter(),formRef=ref<FormInstance>(),loading=ref(false)
const form=reactive({username:'',password:''})
const rules={username:[{required:true,message:'请输入用户名',trigger:'blur'}],password:[{required:true,message:'请输入密码',trigger:'blur'}]}
async function submit(){await formRef.value?.validate();loading.value=true;try{const data=await http.post<{token:string;user:{nickname:string}}>('/api/auth/login',form);localStorage.setItem('crm_token',data.token);localStorage.setItem('crm_nickname',data.user.nickname);ElMessage.success('登录成功');router.push('/dashboard')}finally{loading.value=false}}
</script>
