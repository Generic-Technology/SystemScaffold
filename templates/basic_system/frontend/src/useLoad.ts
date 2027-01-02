import { onMounted, ref, shallowRef } from 'vue'

export function useLoad<T>(load: () => Promise<T>) {
  const data = shallowRef<T>()
  const error = ref('')

  async function reload() {
    data.value = undefined
    error.value = ''
    try {
      data.value = await load()
    } catch (e) {
      error.value = (e as Error).message
    }
  }

  onMounted(reload)
  return { data, error, reload }
}
