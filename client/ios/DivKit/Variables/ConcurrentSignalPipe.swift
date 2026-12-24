import VGSL

final class ConcurrentSignalPipe<T> {
  private struct State {
    var nextKey: UInt64 = 0
    var observers: [UInt64: Observer<T>] = [:]
  }

  private let state = AllocatedUnfairLock(uncheckedState: State())

  var signal: Signal<T> {
    Signal(addObserver: { [weak self] in self?.add($0) ?? .empty })
  }

  func send(_ value: T) {
    let keys = state.withLockUnchecked { Array($0.observers.keys) }
    for key in keys {
      // A previous observer may have disposed this subscription.
      let observer = state.withLockUnchecked { $0.observers[key] }
      observer?.action(value)
    }
  }

  private func add(_ observer: Observer<T>) -> Disposable {
    let key = state.withLockUnchecked { state in
      let key = state.nextKey
      state.nextKey += 1
      state.observers[key] = observer
      return key
    }
    return Disposable { [weak self] in
      // Release the observer and its captures after unlocking.
      _ = self?.state.withLockUnchecked { $0.observers.removeValue(forKey: key) }
    }
  }
}
