import React, { useState } from 'react';
import {
  Modal,
  Platform,
  StyleSheet,
  Text,
  TouchableOpacity,
  TouchableWithoutFeedback,
  View,
} from 'react-native';
import {
  Picker,
  type PickerItemProps,
  type PickerProps,
} from '@react-native-picker/picker';
import { SafeAreaView } from 'react-native-safe-area-context';
import { colors } from '../colors';

// Drop-in replacement for Picker. On iOS the native Picker is an inline wheel
// that steals vertical swipes from the surrounding ScrollView, so render a
// tappable row instead and show the wheel in a bottom sheet. Android's native
// Picker is already a dropdown, so it is used as is.
function DropdownPicker<T>(props: PickerProps<T>) {
  const [visible, setVisible] = useState(false);

  if (Platform.OS !== 'ios') {
    return <Picker {...props} />;
  }

  const {
    selectedValue,
    onValueChange,
    testID,
    enabled = true,
    children,
    ...pickerProps
  } = props;

  const selectedLabel = React.Children.toArray(children)
    .filter(React.isValidElement<PickerItemProps<T>>)
    .find((child) => child.props.value === selectedValue)?.props.label;

  return (
    <>
      <TouchableOpacity
        testID={testID}
        disabled={!enabled}
        onPress={() => setVisible(true)}
        style={[styles.row, !enabled && styles.disabled]}
      >
        <Text style={styles.label} numberOfLines={1}>
          {selectedLabel ?? String(selectedValue ?? '')}
        </Text>
        <Text style={styles.chevron}>▾</Text>
      </TouchableOpacity>
      <Modal
        visible={visible}
        transparent
        animationType="slide"
        onRequestClose={() => setVisible(false)}
      >
        <TouchableWithoutFeedback onPress={() => setVisible(false)}>
          <View style={styles.overlay} />
        </TouchableWithoutFeedback>
        <SafeAreaView edges={['bottom']} style={styles.sheet}>
          <View style={styles.toolbar}>
            <TouchableOpacity
              testID={testID ? `${testID}-done` : undefined}
              onPress={() => setVisible(false)}
            >
              <Text style={styles.done}>Done</Text>
            </TouchableOpacity>
          </View>
          <Picker
            {...pickerProps}
            selectedValue={selectedValue}
            onValueChange={onValueChange}
          >
            {children}
          </Picker>
        </SafeAreaView>
      </Modal>
    </>
  );
}

DropdownPicker.Item = Picker.Item;

export default DropdownPicker;

const styles = StyleSheet.create({
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 16,
    paddingVertical: 12,
    backgroundColor: colors.white,
  },
  label: {
    flex: 1,
    color: colors.slate,
    fontSize: 14,
  },
  chevron: {
    color: colors.gray,
    fontSize: 14,
    marginLeft: 8,
  },
  disabled: {
    opacity: 0.5,
  },
  overlay: {
    flex: 1,
    backgroundColor: '#00000033',
  },
  sheet: {
    backgroundColor: colors.white,
  },
  toolbar: {
    flexDirection: 'row',
    justifyContent: 'flex-end',
    paddingHorizontal: 16,
    paddingVertical: 10,
    borderBottomWidth: StyleSheet.hairlineWidth,
    borderBottomColor: colors.gray,
  },
  done: {
    color: colors.blue,
    fontSize: 16,
    fontWeight: '600',
  },
});
