package ua.com.radiokot.photoprism.features.photoedit

import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import ua.com.radiokot.photoprism.env.data.model.EnvSession
import ua.com.radiokot.photoprism.features.photoedit.logic.GetPhotoInfoUseCase
import ua.com.radiokot.photoprism.features.photoedit.logic.SavePhotoChangesUseCase
import ua.com.radiokot.photoprism.features.photoedit.view.model.PhotoEditViewModel

val photoEditFeatureModule = module {
    scope<EnvSession> {
        factoryOf(::GetPhotoInfoUseCase)
        factoryOf(::SavePhotoChangesUseCase)

        viewModel {
            PhotoEditViewModel(
                getPhotoInfoUseCase = get(),
                savePhotoChangesUseCase = get(),
                labelsRepositoryFactory = get(),
                sessionCapabilitiesRepository = getOrNull(),
            )
        }
    }
}
