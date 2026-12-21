# @anatero/mvi-react

React over the ViewModels of [`com.anatero.kmp:mvi`](https://github.com/anaterohq/anatero-kmp-mvi): a React app draws the same Kotlin ViewModels as the Compose and SwiftUI apps, through a Kotlin/JS bridge, with nothing mapped by hand.

```bash
npm install @anatero/mvi-react
```

Wire it once to your own Kotlin/JS output:

```ts
import { createUseViewModel, screenStates } from '@anatero/mvi-react'
import { viewModelOf, screenStateOf, screenStateFrom } from 'shared'

export const useViewModel = createUseViewModel(viewModelOf)
export const { loadable, screenState } = screenStates({ screenStateOf, screenStateFrom })
```

It gives `createUseViewModel`, pages kept for Back (`Keep`, `disposeParked`), state kept on the history entry (`useEntryState`), and Kotlin values read without a copy per render (`list`, `map`, `set`, `num`, `loadable`). The full guide is in [React on the web](https://github.com/anaterohq/anatero-kmp-mvi#react-on-the-web).

Its version follows `com.anatero.kmp:mvi`'s: use the same one on both sides.
