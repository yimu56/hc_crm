<template>
  <div>
    <div class="page-title"><div><h1>经营数据概览</h1><p>从线索获取到实际回款，持续追踪销售全流程</p></div><div class="toolbar"><el-radio-group v-model="period" @change="load"><el-radio-button value="DAY">日</el-radio-button><el-radio-button value="WEEK">周</el-radio-button><el-radio-button value="MONTH">月</el-radio-button><el-radio-button value="YEAR">年</el-radio-button></el-radio-group><el-date-picker v-model="date" type="date" value-format="YYYY-MM-DD" :clearable="false" style="width:150px" @change="load" /></div></div>
    <div class="stat-grid"><div class="stat-card"><div class="stat-label">新增线索</div><div class="stat-value">{{ metric('lead_count') }}</div><div class="stat-extra">当前统计周期</div></div><div class="stat-card" style="--tint:#eaf0fb"><div class="stat-label">新增商机</div><div class="stat-value">{{ metric('opportunity_count') }}</div><div class="stat-extra">金额 {{ money(metric('opportunity_amount')) }}</div></div><div class="stat-card" style="--tint:#f3edfb"><div class="stat-label">赢单数量</div><div class="stat-value">{{ metric('won_count') }}</div><div class="stat-extra">金额 {{ money(metric('won_amount')) }}</div></div><div class="stat-card" style="--tint:#fff3e5"><div class="stat-label">实际回款</div><div class="stat-value">{{ money(metric('received_amount')) }}</div><div class="stat-extra">到账记录汇总</div></div></div>
    <div class="page-card"><h3 class="chart-title">销售漏斗 <span class="muted" style="font-size:12px;font-weight:400">各阶段商机数量与金额</span></h3><div v-show="funnel.length" ref="chartRef" style="height:420px"></div><div v-if="!funnel.length" class="empty-chart">当前暂无商机数据</div></div>
  </div>
</template>
<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { http } from '../api/http'
import type { OptionModel } from '../types'
const period=ref('MONTH'),date=ref(new Date().toISOString().slice(0,10)),metrics=ref<Record<string,number>>({}),funnel=ref<Record<string,unknown>[]>([]),stages=ref<OptionModel[]>([]),chartRef=ref<HTMLElement>()
let chart:echarts.ECharts|undefined
function metric(key:string){return Number(metrics.value[key]??metrics.value[key.replace(/_([a-z])/g,(_,c)=>c.toUpperCase())]??0)}
function money(value:number){return `¥ ${Number(value||0).toLocaleString('zh-CN',{minimumFractionDigits:2})}`}
async function load(){const data=await http.get<{metrics:Record<string,number>;funnel:Record<string,unknown>[]}>('/api/dashboard',{period:period.value,date:date.value});metrics.value=data.metrics;funnel.value=data.funnel;await nextTick();render()}
function render(){if(!chartRef.value||!funnel.value.length)return;chart=chart||echarts.init(chartRef.value);const ordered=[...funnel.value].sort((a,b)=>(stages.value.find(x=>x.configKey===a.stage_code)?.sortOrder||99)-(stages.value.find(x=>x.configKey===b.stage_code)?.sortOrder||99));chart.setOption({tooltip:{trigger:'item',formatter:(p:unknown)=>{const item=p as {name:string;value:number;data:{amount:number}};return `${item.name}<br/>商机：${item.value} 个<br/>金额：${money(item.data.amount)}`}},color:['#1e958a'],series:[{type:'funnel',left:'12%',width:'76%',minSize:'12%',maxSize:'100%',sort:'none',gap:5,label:{show:true,position:'inside',formatter:'{b}  {c} 个',color:'#fff'},itemStyle:{borderColor:'#fff',borderWidth:2},data:ordered.map(item=>({name:stages.value.find(x=>x.configKey===item.stage_code)?.configValue||String(item.stage_code),value:Number(item.opportunity_count),amount:Number(item.opportunity_amount)}))}]})}
onMounted(async()=>{stages.value=await http.get<OptionModel[]>('/api/system/configs',{type:'SALES_STAGE'});await load();window.addEventListener('resize',()=>chart?.resize())})
onBeforeUnmount(()=>chart?.dispose())
</script>
