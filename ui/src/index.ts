import { definePlugin } from '@halo-dev/ui-shared'
import { markRaw } from 'vue'
import RiFilmLine from '~icons/ri/film-line'
import '@/styles/hongguo.css'

export default definePlugin({
  components: {},
  routes: [
    {
      parentName: 'Root',
      route: {
        path: '/hongguo-drama',
        name: 'HongguoDrama',
        component: () =>
          import(/* webpackChunkName: "ConsoleHongguoDrama" */ './views/ConsoleHongguoDrama.vue'),
        meta: {
          title: '红果追剧',
          searchable: true,
          permissions: ['plugin:hongguo-drama:view'],
          menu: {
            name: '红果追剧',
            group: 'content',
            icon: markRaw(RiFilmLine),
            priority: 4,
          },
        },
      },
    },
  ],
})
