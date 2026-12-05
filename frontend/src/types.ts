export interface BaseModel { id?: number; tenantId?: number; createdAt?: string; updatedAt?: string }
export interface Page<T> { records: T[]; total: number; size: number; current: number; pages: number }
export interface Lead extends BaseModel { companyName: string; contactName?: string; phone?: string; email?: string; sourceChannel?: string; productInterest?: string; intentionLevel?: string; followStatus?: string; ownerId?: number; convertedCustomerId?: number }
export interface Customer extends BaseModel { companyName: string; industry?: string; size?: string; level?: string; customerType?: string; source?: string; region?: string; ownerId?: number; tags?: string }
export interface Contact extends BaseModel { customerId: number; name: string; phone?: string; email?: string; position?: string; decisionLevel?: string }
export interface Opportunity extends BaseModel { name: string; customerId: number; amount: number; stageCode: string; winRate?: number; forecastRate?: number; expectedDate?: string; ownerId?: number; status?: string }
export interface Contract extends BaseModel { contractNo?: string; opportunityId?: number; customerId: number; amount: number; signDate?: string; effectiveDate?: string; expiryDate?: string; status?: string; attachmentUrl?: string; ownerId?: number }
export interface PaymentPlan extends BaseModel { contractId: number; periodNo: number; amount: number; receivedAmount?: number; dueDate: string; status?: string }
export interface PaymentRecord extends BaseModel { planId: number; contractId?: number; amount: number; paidAt: string; transactionNo?: string; remark?: string }
export interface Follow extends BaseModel { bizType: string; bizId: number; followType: string; followTime: string; content: string; nextPlan?: string }
export interface OptionModel { id?: number; configType: string; configKey: string; configValue: string; extra?: string; sortOrder?: number; status?: number; durationDays?: number; nextCodes?: string }
export interface Product extends BaseModel { productNo?: string; name: string; description?: string; specification?: string; unit?: string; price: number; category: string; status?: number }
export interface ProductCategory extends BaseModel { name: string; status?: number; sortOrder?: number; remark?: string }
export interface OpportunityType extends BaseModel { code?: string; name: string; status?: number; sortOrder?: number; remark?: string }
export interface Manufacturer extends BaseModel { code?: string; name: string; contactName?: string; contactPhone?: string; status?: number; remark?: string; typeIds?: number[] }
export interface ExpenseType extends BaseModel { code?: string; name: string; direction: 'INCOME' | 'EXPENSE'; status?: number; sortOrder?: number; remark?: string }
export interface UserModel { id: number; username?: string; nickname: string }
export interface SysUser extends BaseModel { username: string; nickname: string; status?: number; parentId?: number }
export interface SysRole { id: number; code: string; name: string; dataScope?: string }
