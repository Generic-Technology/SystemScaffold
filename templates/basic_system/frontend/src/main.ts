import { createApp } from 'vue'
import 'element-plus/es/components/button/style/css'
import 'element-plus/es/components/dialog/style/css'
import 'element-plus/es/components/icon/style/css'
import 'element-plus/es/components/message/style/css'
import './style.css'
import App from './App.vue'
import product from './product.json'

document.title = product.name
createApp(App).mount('#app')
