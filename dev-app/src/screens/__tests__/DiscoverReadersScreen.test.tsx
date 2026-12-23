import React from 'react';
import {
  Alert,
  Dimensions,
  Modal,
  Platform,
  ScrollView,
  StyleSheet,
} from 'react-native';
import { act, fireEvent, render, within } from '@testing-library/react-native';
import {
  ErrorCode,
  useStripeTerminal,
} from '@stripe/stripe-terminal-react-native';
import type {
  PaymentIntent,
  PaymentMethodSelectionHandler,
  PaymentOption,
  Reader,
} from '../../../../src/types';
import DiscoverReadersScreen from '../DiscoverReadersScreen';
import { PaymentMethodSelectionProvider } from '../../components/PaymentMethodSelectionContext';
import { showErrorAlert } from '../../util/errorHandling';
import { QrModalProvider } from '../../components/QrModalContext';
import AlertDialog from '../../components/AlertDialog';

function TestApp({ discovery = true }: { discovery?: boolean }) {
  return (
    <QrModalProvider>
      <PaymentMethodSelectionProvider>
        {discovery ? <DiscoverReadersScreen /> : null}
      </PaymentMethodSelectionProvider>
    </QrModalProvider>
  );
}

// Share React and RN with the renderer, regardless of dependency hoisting.
jest.mock('react', () =>
  jest.requireActual(
    require.resolve('react', {
      paths: [require.resolve('@testing-library/react-native')],
    })
  )
);
jest.mock('react-native', () =>
  jest.requireActual(
    require.resolve('react-native', {
      paths: [require.resolve('@testing-library/react-native')],
    })
  )
);
jest.mock(
  '@stripe/stripe-terminal-react-native',
  () => ({
    ...jest.requireActual('../../../../src/types'),
    ...jest.requireActual('../../../../src/Errors/ErrorCodes'),
    useStripeTerminal: jest.fn(),
  }),
  { virtual: true }
);
jest.mock(
  '@react-navigation/core',
  () => ({
    useNavigation: () => mockNavigation,
    useRoute: () => ({
      params: { discoveryMethod: 'tapToPay', simulated: true },
    }),
  }),
  { virtual: true }
);
jest.mock(
  'react-native-safe-area-context',
  () => ({
    SafeAreaView: ({ children }: { children: React.ReactNode }) => children,
  }),
  { virtual: true }
);
jest.mock('../../AppContext', () => ({
  AppContext: jest.requireMock<typeof import('react')>('react').createContext({
    autoReconnectOnUnexpectedDisconnect: true,
    setAutoReconnectOnUnexpectedDisconnect: jest.fn(),
  }),
}));
jest.mock('../../util/errorHandling', () => ({ showErrorAlert: jest.fn() }));

const mockNavigation = {
  setOptions: jest.fn(),
  addListener: jest.fn(),
  removeListener: jest.fn(),
  canGoBack: () => false,
};
const reader: Reader.Type = {
  serialNumber: 'tap-to-pay-reader',
  deviceType: 'tapToPay',
  locationStatus: 'set',
  location: { id: 'tml_test' },
  status: 'online',
  simulated: true,
};

const originalPlatform = Platform.OS;
afterEach(() => {
  Platform.OS = originalPlatform;
  jest.restoreAllMocks();
  jest.clearAllMocks();
});

async function connectDiscovery(
  platform: 'ios' | 'android',
  discoveryError?: { code: string; message: string }
) {
  Platform.OS = platform;
  const connectReader = jest.fn().mockResolvedValue({ reader });
  (useStripeTerminal as jest.Mock).mockReturnValue({
    connectReader,
    discoverReaders: jest.fn().mockResolvedValue({ error: discoveryError }),
    discoveredReaders: [reader],
    cancelDiscovering: jest.fn(),
  });
  const screen = render(<TestApp />);
  await act(async () => {
    fireEvent.press(screen.getByTestId('reader-0'));
  });
  return { screen, connectReader };
}

it.each(['ios', 'android'] as const)(
  'does not alert for canceled discovery on %s',
  async (platform) => {
    await connectDiscovery(platform, {
      code: ErrorCode.CANCELED,
      message: 'Discovery canceled',
    });
    expect(showErrorAlert).not.toHaveBeenCalled();
  }
);

it('alerts for other discovery errors', async () => {
  const error = {
    code: ErrorCode.STRIPE_API_CONNECTION_ERROR,
    message: 'Connection failed',
  };
  await connectDiscovery('android', error);
  expect(showErrorAlert).toHaveBeenCalledWith(error, 'Discover readers error');
});

it.each(['ios', 'android'] as const)(
  'registers both payment interaction callbacks when connecting Tap to Pay on %s',
  async (platform) => {
    const { screen, connectReader } = await connectDiscovery(platform);
    expect(connectReader).toHaveBeenCalledTimes(1);
    expect(connectReader).toHaveBeenCalledWith({
      discoveryMethod: 'tapToPay',
      reader,
      locationId: 'tml_test',
      autoReconnectOnUnexpectedDisconnect: true,
      onPaymentMethodSelectionRequired: expect.any(Function),
      onQrCodeDisplayRequired: expect.any(Function),
      ...(platform === 'ios' ? { testReaderUpdate: undefined } : {}),
    });
    if (platform === 'android') {
      expect(connectReader.mock.calls[0][0]).not.toHaveProperty(
        'testReaderUpdate'
      );
    } else {
      const alert = jest.spyOn(Alert, 'alert').mockImplementation(() => {});
      connectReader.mock.calls[0][0].onPaymentMethodSelectionRequired(
        paymentIntent,
        options.slice(0, 3),
        makeCallback()
      );
      expect(alert).toHaveBeenCalledWith(
        'Select Payment Method',
        '3 options available',
        expect.arrayContaining([expect.objectContaining({ text: 'Cancel' })])
      );
      expect(screen.UNSAFE_queryByType(AlertDialog)).toBeNull();
    }
  }
);

const paymentIntent = {} as PaymentIntent.Type;
const options: PaymentOption[] = [
  { index: 10, type: 'card' },
  {
    index: 20,
    type: 'nonCard',
    label: 'First QR',
    paymentMethodType: 'first_qr',
  },
  { index: 30, type: 'nonCard', paymentMethodType: 'second_qr' },
  {
    index: 40,
    type: 'nonCard',
    label: 'Later QR',
    paymentMethodType: 'later_qr',
  },
  { index: 50, type: 'unknown' },
];
const makeCallback = () => ({
  selectPaymentOption: jest.fn().mockResolvedValue({}),
  failPaymentMethodSelection: jest.fn().mockResolvedValue({}),
});

// The provider stays above navigation; the SDK retains the connection handler
// even after discovery has gone away.
async function connectAndLeaveDiscovery() {
  const { screen, connectReader } = await connectDiscovery('android');
  const handler: PaymentMethodSelectionHandler =
    connectReader.mock.calls[0][0].onPaymentMethodSelectionRequired;
  screen.rerender(<TestApp discovery={false} />);
  const callback = makeCallback();
  const request = async (
    availableOptions = options,
    nextCallback = callback
  ) => {
    await act(async () =>
      handler(paymentIntent, availableOptions, nextCallback)
    );
  };
  const qrHandler = connectReader.mock.calls[0][0].onQrCodeDisplayRequired;
  return { screen, callback, request, qrHandler };
}

it.each([3, 5])(
  'shows all %s options with bounded scrolling and fixed actions on a short screen after discovery unmounts',
  async (count) => {
    jest.spyOn(Dimensions, 'get').mockReturnValue({
      width: 320,
      height: 480,
      scale: 1,
      fontScale: 1,
    });
    const { screen, request } = await connectAndLeaveDiscovery();
    await request(options.slice(0, count));
    expect(
      screen.getAllByRole('radio').map((row) => row.props.accessibilityLabel)
    ).toEqual(
      ['Card', 'First QR', 'second_qr', 'Later QR', 'Unknown'].slice(0, count)
    );
    expect(screen.getByText('Cancel')).toBeTruthy();
    expect(screen.getByText('Select')).toBeDisabled();
    const scroll = screen.UNSAFE_getByType(ScrollView);
    expect(StyleSheet.flatten(scroll.props.style).maxHeight).toBe(192);
    expect(within(scroll).getAllByRole('radio')).toHaveLength(count);
    expect(within(scroll).queryByText('Cancel')).toBeNull();
    expect(within(scroll).queryByText('Select')).toBeNull();
    if (count === 5) {
      expect(screen.getByRole('radio', { name: 'Unknown' })).toBeDisabled();
    }
  }
);

it.each([
  ['Later QR', 'later_qr'],
  ['Card', 'card'],
])(
  'submits %s once using the SDK identifier despite competing taps',
  async (label, identifier) => {
    const { screen, callback, request } = await connectAndLeaveDiscovery();
    await request();
    fireEvent.press(screen.getByRole('radio', { name: label }));
    expect(screen.getByText('Select')).toBeEnabled();
    const select = screen.getByText('Select');
    const cancel = screen.getByText('Cancel');
    await act(async () => {
      fireEvent.press(select);
      fireEvent.press(select);
      fireEvent.press(cancel);
    });
    expect(callback.selectPaymentOption).toHaveBeenCalledTimes(1);
    expect(callback.selectPaymentOption).toHaveBeenCalledWith(identifier);
    expect(callback.failPaymentMethodSelection).not.toHaveBeenCalled();
  }
);

it.each(['Cancel', 'Back', 'backdrop'])(
  'cancels once via %s, including rapid competing taps',
  async (dismissal) => {
    const { screen, callback, request } = await connectAndLeaveDiscovery();
    await request();
    fireEvent.press(screen.getByRole('radio', { name: 'Card' }));
    const select = screen.getByText('Select');
    const cancel = screen.getByText('Cancel');
    const modal = screen.UNSAFE_getByType(AlertDialog).findByType(Modal);
    const backdrop = modal.findAll(
      (node) =>
        node.props.onPress &&
        StyleSheet.flatten(node.props.style)?.position === 'absolute'
    )[0];
    await act(async () => {
      if (dismissal === 'Cancel') {
        fireEvent.press(cancel);
      } else if (dismissal === 'Back') {
        modal.props.onRequestClose();
      } else {
        expect(backdrop).toBeDefined();
        fireEvent.press(backdrop!);
      }
      modal.props.onRequestClose();
      fireEvent.press(select);
    });
    expect(callback.failPaymentMethodSelection).toHaveBeenCalledTimes(1);
    expect(callback.failPaymentMethodSelection).toHaveBeenCalledWith(
      'User cancelled'
    );
    expect(callback.selectPaymentOption).not.toHaveBeenCalled();
    expect(screen.UNSAFE_queryByType(AlertDialog)).toBeNull();
  }
);

it('hands off to the app-level QR modal after discovery has unmounted', async () => {
  const { screen, callback, request, qrHandler } =
    await connectAndLeaveDiscovery();
  const qrCallback = {
    confirmQrCodeDisplayed: jest.fn().mockResolvedValue({}),
    failQrCodeDisplay: jest.fn().mockResolvedValue({}),
  };
  callback.selectPaymentOption.mockImplementation(async () => {
    expect(screen.UNSAFE_queryByType(AlertDialog)).toBeNull();
    qrHandler(
      paymentIntent,
      {
        paymentMethodType: 'later_qr',
        imageUrlPng: 'https://example.com/qr.png',
        expiresAtMs: 123456789,
      },
      qrCallback
    );
    return {};
  });
  await request();
  fireEvent.press(screen.getByRole('radio', { name: 'Later QR' }));
  await act(async () => fireEvent.press(screen.getByText('Select')));
  expect(screen.getByText('Scan QR Code to Pay')).toBeTruthy();
  expect(screen.UNSAFE_queryByType(AlertDialog)).toBeNull();
  expect(qrCallback.confirmQrCodeDisplayed).toHaveBeenCalledTimes(1);
});

it('resets selection for fresh requests while a previous callback is unresolved', async () => {
  const { screen, callback, request } = await connectAndLeaveDiscovery();
  let finish!: (value: {}) => void;
  callback.selectPaymentOption.mockReturnValue(
    new Promise((resolve) => {
      finish = resolve;
    })
  );
  await request();
  fireEvent.press(screen.getByRole('radio', { name: 'Later QR' }));
  await act(async () => fireEvent.press(screen.getByText('Select')));
  const nextCallback = makeCallback();
  await request(options, nextCallback);
  expect(screen.getByText('Select')).toBeDisabled();
  expect(
    screen.getByRole('radio', { name: 'Later QR' }).props.accessibilityState
      .checked
  ).toBe(false);
  await act(async () => finish({}));
  expect(screen.getByText('Select')).toBeDisabled();
  await act(async () => fireEvent.press(screen.getByText('Cancel')));
  expect(nextCallback.failPaymentMethodSelection).toHaveBeenCalledTimes(1);
});

it.each(['returned', 'thrown'])(
  'reports %s callback errors through existing error handling',
  async (kind) => {
    const { screen, callback, request } = await connectAndLeaveDiscovery();
    const error = { code: 'CANCELED', message: 'Callback failed' };
    if (kind === 'returned') {
      callback.failPaymentMethodSelection.mockResolvedValue({ error });
    } else {
      callback.failPaymentMethodSelection.mockRejectedValue(error);
    }
    await request();
    await act(async () => fireEvent.press(screen.getByText('Cancel')));
    expect(showErrorAlert).toHaveBeenCalledWith(error);
    expect(screen.UNSAFE_queryByType(AlertDialog)).toBeNull();
  }
);
