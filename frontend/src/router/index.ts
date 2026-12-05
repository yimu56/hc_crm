import { createRouter, createWebHistory } from 'vue-router'
import AppLayout from '../layout/AppLayout.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', component: () => import('../views/LoginView.vue') },
    {
      path: '/', component: AppLayout, redirect: '/dashboard',
      children: [
        { path: 'dashboard', component: () => import('../views/DashboardView.vue'), meta: { title: '数据概览' } },
        { path: 'leads', component: () => import('../views/LeadView.vue'), meta: { title: '线索管理' } },
        { path: 'customers', component: () => import('../views/CustomerView.vue'), meta: { title: '客户与联系人' } },
        { path: 'opportunities', component: () => import('../views/OpportunityView.vue'), meta: { title: '商机管理' } },
        { path: 'contracts', component: () => import('../views/ContractView.vue'), meta: { title: '合同管理' } },
        { path: 'payments', component: () => import('../views/PaymentView.vue'), meta: { title: '回款与发票' } },
        { path: 'base-data', component: () => import('../views/BaseDataView.vue'), meta: { title: '基础信息配置' } },
        { path: 'products', redirect: '/base-data?tab=products' },
        { path: 'users', component: () => import('../views/UserManagementView.vue'), meta: { title: '用户管理' } }
      ]
    }
  ]
})
router.beforeEach(to => {
  if (to.path !== '/login' && !localStorage.getItem('crm_token')) return '/login'
  if (to.path === '/login' && localStorage.getItem('crm_token')) return '/dashboard'
  document.title = `${to.meta.title || '登录'} · HC CRM`
})
export default router
