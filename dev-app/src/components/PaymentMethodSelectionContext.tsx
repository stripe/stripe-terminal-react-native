import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useRef,
  useState,
} from 'react';
import {
  Pressable,
  ScrollView,
  StyleSheet,
  Text,
  useWindowDimensions,
} from 'react-native';
import type { PaymentMethodSelectionHandler } from '@stripe/stripe-terminal-react-native';
import AlertDialog from './AlertDialog';
import { colors } from '../colors';
import { showErrorAlert } from '../util/errorHandling';

type SelectionRequest = {
  options: Parameters<PaymentMethodSelectionHandler>[1];
  callback: Parameters<PaymentMethodSelectionHandler>[2];
};
type Completion = ReturnType<
  SelectionRequest['callback']['selectPaymentOption']
>;

const PaymentMethodSelectionContext =
  createContext<PaymentMethodSelectionHandler | null>(null);

export function usePaymentMethodSelection() {
  const context = useContext(PaymentMethodSelectionContext);
  if (!context) {
    throw new Error(
      'usePaymentMethodSelection must be used within PaymentMethodSelectionProvider'
    );
  }
  return context;
}

export function PaymentMethodSelectionProvider({
  children,
}: {
  children: React.ReactNode;
}) {
  const [request, setRequest] = useState<SelectionRequest | null>(null);
  const [selectedIndex, setSelectedIndex] = useState<number | null>(null);
  const pendingRef = useRef<SelectionRequest | null>(null);
  const completionRef = useRef<(() => Completion) | null>(null);
  const { height } = useWindowDimensions();

  const showSelection = useCallback<PaymentMethodSelectionHandler>(
    (_paymentIntent, options, callback) => {
      const nextRequest = { options, callback };
      pendingRef.current = nextRequest;
      setSelectedIndex(null);
      setRequest(nextRequest);
    },
    []
  );

  const resolve = (optionType?: string) => {
    // Consume synchronously: stale handlers and rapid Select/Cancel taps are no-ops.
    if (!request || pendingRef.current !== request) {
      return;
    }
    pendingRef.current = null;
    completionRef.current = () =>
      optionType
        ? request.callback.selectPaymentOption(optionType)
        : request.callback.failPaymentMethodSelection('User cancelled');
    setSelectedIndex(null);
    setRequest(null);
  };

  useEffect(() => {
    // Commit removal of the picker before the SDK can request the QR modal.
    const complete = completionRef.current;
    completionRef.current = null;
    if (complete) {
      const finish = async () => {
        try {
          const { error } = await complete();
          if (error) {
            showErrorAlert(error);
          }
        } catch (error) {
          showErrorAlert(error);
        }
      };
      finish();
    }
  }, [request]);

  const selectedOption =
    selectedIndex === null ? undefined : request?.options[selectedIndex];
  const selectedType =
    selectedOption?.type === 'card'
      ? 'card'
      : selectedOption?.paymentMethodType;

  return (
    <PaymentMethodSelectionContext.Provider value={showSelection}>
      {children}
      {request && (
        <AlertDialog
          visible
          title="Select Payment Method"
          onDismiss={() => resolve()}
          buttons={[
            { text: 'Cancel', onPress: () => resolve() },
            {
              text: 'Select',
              disabled: !selectedType,
              onPress: () => {
                if (selectedType) {
                  resolve(selectedType);
                }
              },
            },
          ]}
        >
          <ScrollView style={{ maxHeight: height * 0.4 }}>
            {request.options.map((option, index) => {
              const label =
                option.label ||
                (option.type === 'card'
                  ? 'Card'
                  : option.paymentMethodType || 'Unknown');
              const disabled =
                option.type !== 'card' && !option.paymentMethodType;
              return (
                <Pressable
                  key={index}
                  accessibilityRole="radio"
                  accessibilityLabel={label}
                  accessibilityState={{
                    checked: selectedIndex === index,
                    disabled,
                  }}
                  disabled={disabled}
                  onPress={() => setSelectedIndex(index)}
                  style={styles.option}
                >
                  <Text style={styles.radio}>
                    {selectedIndex === index ? '◉' : '○'}
                  </Text>
                  <Text style={[styles.label, disabled && styles.disabled]}>
                    {label}
                  </Text>
                </Pressable>
              );
            })}
          </ScrollView>
        </AlertDialog>
      )}
    </PaymentMethodSelectionContext.Provider>
  );
}

const styles = StyleSheet.create({
  option: {
    flexDirection: 'row',
    alignItems: 'center',
    minHeight: 48,
    paddingVertical: 12,
  },
  radio: {
    color: colors.blurple,
    fontSize: 24,
    marginRight: 12,
  },
  label: {
    color: colors.dark_gray,
    fontSize: 16,
    flex: 1,
  },
  disabled: {
    opacity: 0.35,
  },
});
