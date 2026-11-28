import axios, { type AxiosRequestConfig } from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'

export interface ApiResponse<T> { code: number; message: string; data: T; timestamp: number }
const client = axios.create({ baseURL: '/', timeout: 30000 })
client.interceptors.request.use(config => {
  const token = localStorage.getItem('crm_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})
client.interceptors.response.use(response => {
  const body = response.data as ApiResponse<unknown>
  if (body && typeof body.code === 'number' && body.code !== 0) {
    ElMessage.error(body.message || '请求失败')
    return Promise.reject(new Error(body.message))
  }
  return response
}, error => {
  const message = error.response?.data?.message || '网络或服务异常'
  ElMessage.error(message)
  if (error.response?.status === 401) {
    localStorage.removeItem('crm_token')
    if (router.currentRoute.value.path !== '/login') router.push('/login')
  }
  return Promise.reject(error)
})

/** 统一解包后端响应，仅保留业务数据。 */
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await client.request<ApiResponse<T>>(config)
  return response.data.data
}
export const http = {
  get: <T>(url: string, params?: object) => request<T>({ method: 'GET', url, params }),
  post: <T>(url: string, data?: object) => request<T>({ method: 'POST', url, data }),
  put: <T>(url: string, data?: object) => request<T>({ method: 'PUT', url, data }),
  delete: <T>(url: string) => request<T>({ method: 'DELETE', url })
}
export default client
