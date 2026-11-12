import { createApp } from 'vue'
import { createPinia } from 'pinia'
import { ElButton } from 'element-plus'
// 按需样式：每个组件的 style/css 会自动带上它依赖的组件样式
import 'element-plus/es/components/button/style/css'
import 'element-plus/es/components/dialog/style/css'
import 'element-plus/es/components/form/style/css'
import 'element-plus/es/components/form-item/style/css'
import 'element-plus/es/components/input/style/css'
import 'element-plus/es/components/option/style/css'
import 'element-plus/es/components/radio/style/css'
import 'element-plus/es/components/radio-group/style/css'
import 'element-plus/es/components/select/style/css'
import 'element-plus/es/components/tag/style/css'
// 以函数方式调用的反馈组件，样式需要单独引入
import 'element-plus/es/components/message/style/css'
import 'element-plus/es/components/message-box/style/css'
import './styles/tokens.css'
import App from './App.vue'
import router from './router'

const app = createApp(App)
app.use(createPinia())
app.use(router)

// 全局只注册每个页面都用的按钮；其余组件在各自页面里按需引入，
// 这样登录页 / 学生端首屏不用为管理端的选择器、弹窗买单。
app.component(ElButton.name as string, ElButton)

app.mount('#app')
