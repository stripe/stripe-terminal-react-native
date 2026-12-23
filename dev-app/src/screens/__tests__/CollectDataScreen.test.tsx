import React from 'react';
import { act, fireEvent, render } from '@testing-library/react-native';
import { useStripeTerminal } from '@stripe/stripe-terminal-react-native';
import CollectDataScreen from '../CollectDataScreen';
import { api } from '../../AppContext';
import { LogContext } from '../../components/LogContext';

// The dev app has its own dependencies. Use the test renderer's React and RN.
jest.mock('../../../node_modules/react', () =>
  jest.requireActual('../../../../node_modules/react')
);
jest.mock('../../../node_modules/react-native', () =>
  jest.requireActual('../../../../node_modules/react-native')
);
jest.mock(
  '@stripe/stripe-terminal-react-native',
  () => ({
    ...jest.requireActual('../../../../src/types'),
    useStripeTerminal: jest.fn(),
  }),
  { virtual: true }
);
jest.mock(
  '@react-navigation/core',
  () => ({
    useNavigation: () => ({ navigate: jest.fn() }),
  }),
  { virtual: true }
);
jest.mock(
  'react-native-keyboard-aware-scroll-view',
  () => ({
    KeyboardAwareScrollView: jest.requireActual(
      '../../../../node_modules/react-native'
    ).ScrollView,
  }),
  { virtual: true }
);
jest.mock('../../api/api', () => ({
  Api: class {
    retrieveReaderCollectedData = jest.fn();
  },
}));
jest.mock(
  '@react-native-picker/picker',
  () => {
    const ReactForPicker = jest.requireActual<typeof import('react')>(
      '../../../../node_modules/react'
    );
    const { View, Text } = jest.requireActual(
      '../../../../node_modules/react-native'
    );
    const Picker = Object.assign(
      (props: any) => ReactForPicker.createElement(View, props),
      {
        Item: ({ label }: { label: string }) =>
          ReactForPicker.createElement(Text, {}, label),
      }
    );
    return { Picker };
  },
  { virtual: true }
);

const sdk = {
  collectData: jest.fn(),
  cancelCollectData: jest.fn(),
};
const addLogs = jest.fn();

function renderCollectDataScreen() {
  return render(
    <LogContext.Provider
      value={{
        logs: [],
        addLogs,
        clearLogs: jest.fn(),
        cancel: null,
        setCancel: jest.fn(),
      }}
    >
      <CollectDataScreen />
    </LogContext.Provider>
  );
}

describe('dev-app collect data', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    (useStripeTerminal as jest.Mock).mockReturnValue(sdk);
  });

  it('retrieves and logs the swiped magstripe data', async () => {
    sdk.collectData.mockResolvedValue({
      collectedData: { stripeId: 'tmrcd_123', created: '1', livemode: false },
    });
    (api.retrieveReaderCollectedData as jest.Mock).mockResolvedValue({
      id: 'tmrcd_123',
      object: 'terminal.reader_collected_data',
      created: 1,
      livemode: false,
      type: 'magstripe',
      magstripe: { data: '6011000990139424=2512' },
    });

    const screen = renderCollectDataScreen();
    await act(async () => {
      fireEvent.press(screen.getByText('Collect magstripe data'));
    });

    expect(api.retrieveReaderCollectedData).toHaveBeenCalledWith('tmrcd_123');
    expect(addLogs).toHaveBeenCalledWith({
      name: 'Collect Data',
      events: [
        expect.objectContaining({
          name: 'Collected Data',
          metadata: expect.objectContaining({
            magstripe: '{"data":"6011000990139424=2512"}',
          }),
        }),
      ],
    });
  });

  it('logs a retrieval failure', async () => {
    sdk.collectData.mockResolvedValue({
      collectedData: { stripeId: 'tmrcd_123', created: '1', livemode: false },
    });
    (api.retrieveReaderCollectedData as jest.Mock).mockResolvedValue({
      error: { code: 'resource_missing', message: 'No such object.' },
    });

    const screen = renderCollectDataScreen();
    await act(async () => {
      fireEvent.press(screen.getByText('Collect magstripe data'));
    });

    expect(addLogs).toHaveBeenCalledWith({
      name: 'Collect Data',
      events: [
        expect.objectContaining({
          name: 'Retrieve Collected Data Failed',
          metadata: {
            errorCode: 'resource_missing',
            errorMessage: 'No such object.',
          },
        }),
      ],
    });
  });

  it('does not retrieve NFC UID results', async () => {
    sdk.collectData.mockResolvedValue({
      collectedData: { nfcUid: '04a1b2', created: '1', livemode: false },
    });

    const screen = renderCollectDataScreen();
    await act(async () => {
      fireEvent.press(screen.getByText('Collect NFC UID'));
    });

    expect(api.retrieveReaderCollectedData).not.toHaveBeenCalled();
  });
});
