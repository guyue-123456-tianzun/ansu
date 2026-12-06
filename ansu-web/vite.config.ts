import { defineConfig } from 'vite'
import vue from '@vitejs/plugin-vue'

export default defineConfig({
  plugins: [vue()],
  // 只预构建 index.html 入口，避免把 mockups/ 下的独立原型页当作入口扫描
  optimizeDeps: {
    entries: ['index.html'],
  },
  server: {
    port: 5173,
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true,
      },
      '/uploads': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true,
      },
    },
  },
  // 预览生产包时同样需要把 /api 代理到后端，否则本地无法验证构建产物
  preview: {
    port: 4173,
    proxy: {
      '/api': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true,
      },
      '/uploads': {
        target: 'http://127.0.0.1:8080',
        changeOrigin: true,
      },
    },
  },
  build: {
    outDir: 'dist',
    sourcemap: false,
    chunkSizeWarningLimit: 700,
    rollupOptions: {
      output: {
        // 把体积大且更新频率低的依赖拆成独立 vendor 包，便于缓存与定位。
        // Element Plus 不做强制合并：按页面注册后交给 Rollup 按路由拆，
        // 首屏不必加载只有管理端/证据页才用的选择器与弹窗。
        manualChunks(id) {
          if (!id.includes('node_modules')) return
          const path = id.replace(/\\/g, '/')
          if (path.includes('/echarts/') || path.includes('/zrender/')) return 'vendor-echarts'
          if (
            path.includes('/vue/') ||
            path.includes('/@vue/') ||
            path.includes('/vue-router/') ||
            path.includes('/pinia/')
          ) {
            return 'vendor-vue'
          }
        },
      },
    },
  },
})
