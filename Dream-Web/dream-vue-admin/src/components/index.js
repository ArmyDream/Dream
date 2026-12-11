/**
 * 通用组件统一注册：components 目录下的组件全部在此登记，
 * 业务页面直接使用组件名即可，不需要再单独 import。
 */
import Vue from 'vue'
import PageContainer from './PageContainer/index.vue'
import Pagination from './Pagination/index.vue'
import DictSelect from './DictSelect/index.vue'
import DictTag from './DictTag/index.vue'
import SearchForm from './SearchForm/index.vue'
import SearchField from './SearchForm/SearchField.vue'
import SearchTree from './SearchForm/SearchTree.vue'
import BaseTable from './BaseTable/index.vue'
import BaseDialog from './BaseDialog/index.vue'
import BaseDrawer from './BaseDrawer/index.vue'
import BaseForm from './BaseForm/index.vue'
import BaseFormDialog from './BaseFormDialog/index.vue'
import DynamicTable from './DynamicTable/index.vue'
import TableCell from './DynamicTable/TableCell.vue'
import TableActions from './TableActions/index.vue'
import HeadActions from './HeadActions/index.vue'
import BaseTag from './BaseTag/index.vue'
import BaseButton from './BaseButton/index.vue'
import ActionButton from './ActionButton/index.vue'
import CopyText from './CopyText/index.vue'
import BaseUpload from './BaseUpload/index.vue'
import FileUploader from './FileUploader/index.vue'
import FilePreview from './FileUploader/FilePreview.vue'
import ImageCropper from './FileUploader/ImageCropper.vue'
import FileAvatar from './FileAvatar/index.vue'
import IconSelect from './IconSelect/index.vue'
import DetailView from './DetailView/index.vue'
import EmptyState from './EmptyState/index.vue'
import FormField from './FormField/index.vue'
import FormLabel from './FormLabel/index.vue'
import FormLabelHelp from './FormLabelHelp/index.vue'
import CollapseTransition from './CollapseTransition/index.vue'
import FullscreenToggle from './FullscreenToggle/index.vue'
import TreePanel from './TreePanel/index.vue'
import SvgIcon from './SvgIcon.vue'

const components = {
  PageContainer,
  Pagination,
  DictSelect,
  DictTag,
  SearchForm,
  SearchField,
  SearchTree,
  BaseTable,
  BaseDialog,
  BaseDrawer,
  BaseForm,
  BaseFormDialog,
  DynamicTable,
  TableCell,
  TableActions,
  HeadActions,
  BaseTag,
  BaseButton,
  ActionButton,
  CopyText,
  BaseUpload,
  FileUploader,
  FilePreview,
  ImageCropper,
  FileAvatar,
  IconSelect,
  DetailView,
  EmptyState,
  FormField,
  FormLabel,
  FormLabelHelp,
  CollapseTransition,
  FullscreenToggle,
  TreePanel,
  SvgIcon
}

/** 全局注册通用组件 */
export function registerComponents() {
  Object.keys(components).forEach(name => Vue.component(name, components[name]))
}

export default components
