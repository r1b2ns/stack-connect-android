package one.zerosixteen.stackconnect.feature.projects

import one.zerosixteen.stackconnect.core.model.StackProjectItem
import one.zerosixteen.stackconnect.core.navigation.DeliveryLookup
import one.zerosixteen.stackconnect.core.navigation.DeliveryRoute
import one.zerosixteen.stackconnect.core.navigation.FeatureEntry
import one.zerosixteen.stackconnect.core.navigation.RevenueRoute
import one.zerosixteen.stackconnect.core.now.nowDataModule
import one.zerosixteen.stackconnect.feature.projects.common.ProjectChanges
import one.zerosixteen.stackconnect.feature.projects.delivery.DeliveryDependencies
import one.zerosixteen.stackconnect.feature.projects.delivery.DeliveryViewModel
import one.zerosixteen.stackconnect.feature.projects.delivery.StoredDeliveryLookup
import one.zerosixteen.stackconnect.feature.projects.detail.ProjectViewModel
import one.zerosixteen.stackconnect.feature.projects.editor.EditorDependencies
import one.zerosixteen.stackconnect.feature.projects.editor.EditorMode
import one.zerosixteen.stackconnect.feature.projects.editor.EditorViewModel
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListDependencies
import one.zerosixteen.stackconnect.feature.projects.list.ProjectListViewModel
import one.zerosixteen.stackconnect.feature.projects.picker.ItemPickerViewModel
import one.zerosixteen.stackconnect.feature.projects.revenue.RevenueDependencies
import one.zerosixteen.stackconnect.feature.projects.revenue.RevenueViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind
import org.koin.dsl.module

/** The projects, the followed deliveries and the revenue. Needs `syncModule` and `deliveriesModule`. */
val projectsModule: Module = module {
    // The tracker follows a live delivery the way Now does.
    includes(nowDataModule)
    single { ProjectsEntry() } bind FeatureEntry::class
    factory { ProjectChanges(get(), get()) }
    viewModel { ProjectListViewModel(ProjectListDependencies(get(), get(), get(), get(), get()), get()) }
    viewModel { (id: String) -> ProjectViewModel(id, get(), get(), get(), get()) }
    viewModel { (mode: EditorMode) -> EditorViewModel(mode, EditorDependencies(get(), get(), get(), get()), get()) }
    viewModel { (initial: List<StackProjectItem>) -> ItemPickerViewModel(initial, get(), get(), get()) }

    single<DeliveryLookup> { StoredDeliveryLookup(get(), get()) }
    viewModel { (route: DeliveryRoute) ->
        DeliveryViewModel(route, DeliveryDependencies(get(), get(), get(), get(), get(), get(), get(), get(), getOrNull()), get())
    }
    viewModel { (route: RevenueRoute) -> RevenueViewModel(route, RevenueDependencies(get(), get(), get(), get(), get()), get()) }
}
