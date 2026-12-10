/**
 * Vuex 根 store：聚合各模块与全局 getters
 */
import Vue from 'vue'
import Vuex from 'vuex'
import user from './modules/user'
import dict from './modules/dict'
import theme from './modules/theme'
import settings from './modules/settings'
import tagsView from './modules/tagsView'
import permission from './modules/permission'

Vue.use(Vuex)

export default new Vuex.Store({
  modules: {
    user,
    dict,
    theme,
    settings,
    tagsView,
    permission
  },
  getters: {
    token: state => state.user.token,
    profile: state => state.user.profile,
    profileLoaded: state => state.user.profileLoaded,
    permissions: state => state.user.permissions,
    superAdmin: state => state.user.superAdmin,
    dictMap: state => state.dict.dictMap,
    themeMode: state => state.theme.mode,
    themePrimary: state => state.theme.primary,
    layoutStyle: state => state.settings.layoutStyle,
    sidebarTheme: state => state.settings.sidebarTheme,
    appName: state => state.settings.appName,
    appShortName: state => state.settings.appShortName,
    showTagsView: state => state.settings.showTagsView,
    showTagsIcon: state => state.settings.showTagsIcon,
    persistTags: state => state.settings.persistTags,
    showFooter: state => state.settings.showFooter,
    sidebarCollapse: state => state.settings.collapse,
    routes: state => state.permission.routes,
    addRoutes: state => state.permission.addRoutes,
    routesLoaded: state => state.permission.routesLoaded,
    visitedViews: state => state.tagsView.visitedViews,
    cachedViews: state => state.tagsView.cachedViews
  }
})