import type { BusinessPage } from '../business'
import DemoPage from '../DemoPage.vue'
import { demoPage } from '../demo'

export const modules: BusinessPage[] = [
  { ...demoPage, component: DemoPage },
]
