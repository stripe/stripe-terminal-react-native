import React from 'react';
import { Platform } from 'react-native';
import { fireEvent, render } from '@testing-library/react-native';
import DropdownPicker from '../DropdownPicker';

// The dev app has its own dependencies. Use the test renderer's React and RN.
jest.mock('../../../node_modules/react', () =>
  jest.requireActual('../../../../node_modules/react')
);
jest.mock('../../../node_modules/react-native', () =>
  jest.requireActual('../../../../node_modules/react-native')
);
jest.mock(
  'react-native-safe-area-context',
  () => ({
    SafeAreaView: ({ children }: { children: React.ReactNode }) => children,
  }),
  { virtual: true }
);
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
      (props: any) =>
        ReactForPicker.createElement(View, {
          ...props,
          testID: props.testID ?? 'native-picker',
        }),
      {
        Item: ({ label }: { label: string }) =>
          ReactForPicker.createElement(Text, {}, label),
      }
    );
    return { Picker };
  },
  { virtual: true }
);

const OPTIONS = [
  { label: 'US Dollar', value: 'usd' },
  { label: 'Euro', value: 'eur' },
];

function renderPicker(onValueChange = jest.fn()) {
  return render(
    <DropdownPicker
      selectedValue="eur"
      testID="currency"
      onValueChange={onValueChange}
    >
      {OPTIONS.map((o) => (
        <DropdownPicker.Item key={o.value} label={o.label} value={o.value} />
      ))}
    </DropdownPicker>
  );
}

describe('DropdownPicker', () => {
  const originalOS = Platform.OS;

  afterEach(() => {
    Platform.OS = originalOS;
  });

  it('on iOS shows the selected label and opens the wheel on tap', () => {
    Platform.OS = 'ios';
    const onValueChange = jest.fn();
    const screen = renderPicker(onValueChange);

    expect(screen.getByText('Euro')).toBeTruthy();
    expect(screen.queryByTestId('native-picker')).toBeNull();

    fireEvent.press(screen.getByTestId('currency'));
    fireEvent(screen.getByTestId('native-picker'), 'valueChange', 'usd', 0);
    expect(onValueChange).toHaveBeenCalledWith('usd', 0);

    fireEvent.press(screen.getByTestId('currency-done'));
    expect(screen.queryByTestId('native-picker')).toBeNull();
  });

  it('on Android renders the native picker directly', () => {
    Platform.OS = 'android';
    const screen = renderPicker();

    expect(screen.getByTestId('currency')).toBeTruthy();
    expect(screen.queryByTestId('currency-done')).toBeNull();
  });
});
