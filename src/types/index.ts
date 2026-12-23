import type { Refund } from './Refund';
import type { PaymentIntent } from './PaymentIntent';
import type { Reader } from './Reader';
import type { TestReaderUpdate } from './Reader';
import type { SetupIntent } from './SetupIntent';
import type { StripeError } from './StripeError';

export * from './StripeError';
export * from './Reader';
export * from './SetupIntent';
export * from './PaymentIntent';
export * from './Refund';

/**
 * Represents a payment option
 * Used when a reader supports multiple payment methods (e.g., card + QR code).
 *
 * @see onPaymentMethodSelectionRequired
 */
export type PaymentOption = {
  /**
   * Position of this option in the availablePaymentOptions list. Informational only and
   * not used by the native SDKs; selectPaymentOption() takes the option's
   * `paymentMethodType` ('card' for card options), not this index.
   */
  index: number;
  /** Type of payment: 'card' for any card payment method, 'nonCard' for non-card methods (e.g. QR-based) */
  type: 'card' | 'nonCard' | 'unknown';
  /** Human-readable label for the payment option */
  label?: string;
  /** The payment method type to pass to selectPaymentOption(); 'card' for card options */
  paymentMethodType?: string;
};

/**
 * Data required to display a QR code
 * The customer scans this QR code with their mobile payment app to complete the transaction.
 *
 * @see onQrCodeDisplayRequired
 */
export type QrCodeDisplayData = {
  /** URL to a PNG image of the QR code */
  imageUrlPng: string;
  /** URL to an SVG image of the QR code */
  imageUrlSvg?: string;
  /** Unix timestamp (in milliseconds) when the QR code expires */
  expiresAtMs: number;
  /** The payment method type this QR code is for */
  paymentMethodType: string;
};

/**
 * Handler for payment method selection events.
 * Called when a mobile Bluetooth reader supports multiple payment options.
 *
 * Registered when `connectReader` is called. A React Native reload requires
 * calling `connectReader` again to re-register this handler with the new
 * JavaScript runtime.
 */
export type PaymentMethodSelectionHandler = (
  paymentIntent: PaymentIntent.Type,
  availablePaymentOptions: PaymentOption[],
  callback: {
    selectPaymentOption: (paymentOptionType: string) => Promise<{ error?: StripeError }>;
    failPaymentMethodSelection: (error?: string) => Promise<{ error?: StripeError }>;
  }
) => void;

/**
 * Handler for QR code display events.
 * Called when the SDK needs to display a QR code for payment.
 *
 * Registered when `connectReader` is called. A React Native reload requires
 * calling `connectReader` again to re-register this handler with the new
 * JavaScript runtime.
 */
export type QrCodeDisplayHandler = (
  paymentIntent: PaymentIntent.Type,
  qrData: QrCodeDisplayData,
  callback: {
    confirmQrCodeDisplayed: () => Promise<{ error?: StripeError }>;
    failQrCodeDisplay: (error?: string) => Promise<{ error?: StripeError }>;
  }
) => void;

export type InitParams = {
  logLevel?: LogLevel;

  /**
   * Configures localization of API error messages returned by the React Native SDK.
   *
   * This value is applied during SDK initialization. Changing it after the SDK
   * has initialized does not update localization for the current app session.
   * To use a different locale config, restart the app and initialize the SDK
   * with the new value.
   */
  localeConfig: LocaleConfig;
};

/**
 * Configures localization of API error messages returned by the React Native SDK.
 */
export type LocaleConfig =
  | HardcodedLocaleConfig
  | CardLanguagePreferenceLocaleConfig;

/**
 * Localizes API error messages to a fixed locale.
 *
 * If the locale is not supported, messages fall back to English (`en-US`).
 */
export type HardcodedLocaleConfig = {
  type: 'hardcoded';
  locale: string;
};

/**
 * Localizes API error messages to the cardholder's preferred language when
 * available, falling back to the device locale otherwise.
 */
export type CardLanguagePreferenceLocaleConfig = {
  type: 'cardLanguagePreferenceIfAvailable';
};

export type SetConnectionTokenParams = {
  token?: string;
  error?: string;
};

export type LogLevel = LogLevelIOS | LogLevelAndroid;
export type LogLevelIOS = 'none' | 'verbose';
export type LogLevelAndroid = 'none' | 'verbose' | 'error' | 'warning';

export type DiscoverReadersParams =
  | DiscoverBluetoothScanParams
  | DiscoverBluetoothProximityParams
  | DiscoverInternetParams
  | DiscoverUsbParams
  | DiscoverAppsOnDevicesParams
  | DiscoverTapToPayParams;

export type DiscoverBluetoothScanParams = {
  discoveryMethod: 'bluetoothScan';
  timeout?: number;
  simulated?: boolean;
};

export type DiscoverBluetoothProximityParams = {
  discoveryMethod: 'bluetoothProximity';
  simulated?: boolean;
};

export type DiscoverInternetParams = {
  discoveryMethod: 'internet';
  timeout?: number;
  simulated?: boolean;
  locationId?: string;
  discoveryFilter?: DiscoveryFilter;
};

export type DiscoverUsbParams = {
  discoveryMethod: 'usb';
  timeout?: number;
  simulated?: boolean;
};

export type DiscoverAppsOnDevicesParams = {
  discoveryMethod: 'appsOnDevices';
};

export type DiscoverTapToPayParams = {
  discoveryMethod: 'tapToPay';
  simulated?: boolean;
};

export type DiscoveryFilter =
  | DiscoveryFilterNone
  | DiscoveryFilterReaderId
  | DiscoveryFilterSerialNumber;
export type DiscoveryFilterNone = {};
export type DiscoveryFilterReaderId = {
  readerId: string;
};
export type DiscoveryFilterSerialNumber = {
  serialNumber: string;
};

export type GetLocationsParams = {
  limit?: number;
  endingBefore?: string;
  startingAfter?: string;
};

export type EasyConnectParams =
  | EasyConnectInternetParams
  | EasyConnectTapToPayParams
  | EasyConnectAppsOnDevicesParams;

export type EasyConnectInternetParams = {
  discoveryMethod: 'internet';
  timeout?: number;
  simulated?: boolean;
  locationId?: string;
  discoveryFilter?: DiscoveryFilter;
  failIfInUse?: boolean;
};

export type EasyConnectTapToPayParams = {
  discoveryMethod: 'tapToPay';
  simulated?: boolean;
  locationId: string;
  autoReconnectOnUnexpectedDisconnect?: boolean;
  merchantDisplayName?: string;
  onBehalfOf?: string;
  tosAcceptancePermitted?: boolean;
};

export enum AppTransitionPreset {
  SlideFromBottom = 'slideFromBottom',
}

export type AppTransitionAnimation =
  | { type: 'systemDefault' }
  | { type: 'preset'; preset: AppTransitionPreset }
  | { type: 'custom'; enterAnim: number; exitAnim: number };

export type EasyConnectAppsOnDevicesParams = {
  discoveryMethod: 'appsOnDevices';
  appTransitionAnimation?: AppTransitionAnimation;
};

export type ConnectReaderParams =
  | ConnectBluetoothReaderParams
  | ConnectBluetoothProximityReaderParams
  | ConnectUsbReaderParams
  | ConnectTapToPayParams
  | ConnectAppsOnDevicesParams
  | ConnectInternetReaderParams;

export type ConnectBluetoothReaderParams = {
  discoveryMethod: 'bluetoothScan';
  reader: Reader.Type;
  locationId: string;
  autoReconnectOnUnexpectedDisconnect?: boolean;
  onPaymentMethodSelectionRequired?: PaymentMethodSelectionHandler;
  onQrCodeDisplayRequired?: QrCodeDisplayHandler;
  /** Configures a simulated reader update for testing. Only used in test mode. */
  testReaderUpdate?: TestReaderUpdate;
};

export type ConnectBluetoothProximityReaderParams = {
  discoveryMethod: 'bluetoothProximity';
  reader: Reader.Type;
  locationId: string;
  autoReconnectOnUnexpectedDisconnect?: boolean;
  onPaymentMethodSelectionRequired?: PaymentMethodSelectionHandler;
  onQrCodeDisplayRequired?: QrCodeDisplayHandler;
  /** Configures a simulated reader update for testing. Only used in test mode. */
  testReaderUpdate?: TestReaderUpdate;
};

export type ConnectUsbReaderParams = {
  discoveryMethod: 'usb';
  reader: Reader.Type;
  locationId: string;
  autoReconnectOnUnexpectedDisconnect?: boolean;
  onPaymentMethodSelectionRequired?: PaymentMethodSelectionHandler;
  onQrCodeDisplayRequired?: QrCodeDisplayHandler;
  /** Configures a simulated reader update for testing. Only used in test mode. */
  testReaderUpdate?: TestReaderUpdate;
};

export type ConnectTapToPayParams = {
  discoveryMethod: 'tapToPay';
  reader: Reader.Type;
  locationId: string;
  onBehalfOf?: string;
  merchantDisplayName?: string;
  tosAcceptancePermitted?: boolean;
  autoReconnectOnUnexpectedDisconnect?: boolean;
  onPaymentMethodSelectionRequired?: PaymentMethodSelectionHandler;
  onQrCodeDisplayRequired?: QrCodeDisplayHandler;
  /**
   * iOS only. Setting this on Android will result in an error.
   * Only `none`, `required`, and `random` types are supported for
   * Tap to Pay iPhone readers.
   */
  testReaderUpdate?: TestReaderUpdate;
};

export type ConnectAppsOnDevicesParams = {
  discoveryMethod: 'appsOnDevices';
  reader: Reader.Type;
  appTransitionAnimation?: AppTransitionAnimation;
};

export type ConnectInternetReaderParams = {
  discoveryMethod: 'internet';
  reader: Reader.Type;
  failIfInUse?: boolean;
};

export type LineItem = {
  displayName: string;
  quantity: number;
  amount: number;
};

export type Cart = {
  currency: string;
  tax: number;
  total: number;
  lineItems: LineItem[];
};

export type LocationStatus = 'notSet' | 'set' | 'unknown';

export type NextAction = {
  type?: string;
  wechatPayDisplayQrCode?: WechatPayDisplayQrCode;
  redirectToUrl?: RedirectToUrl;
  useStripeSdk?: UseStripeSdk;
};

export type RedirectToUrl = {
  url?: string;
  returnUrl?: string;
};

export type WechatPayDisplayQrCode = {
  data?: string;
  hostedInstructionsUrl?: string;
  imageDataUrl?: string;
  imageUrlPng?: string;
  imageUrlSvg?: string;
};

export type UseStripeSdk = {
  type?: string;
};

export type InitializeResultType =
  | {
    reader?: Reader.Type;
    error?: undefined;
  }
  | { error: StripeError; reader?: undefined };

export type DiscoverReadersResultType = {
  error?: StripeError;
};

export type CancelDiscoveringResultType = {
  error?: StripeError;
};

export type ConnectReaderResultType =
  | {
    reader: Reader.Type;
    error?: undefined;
  }
  | { reader?: undefined; error: StripeError };

export type DisconnectReaderResultType = {
  error?: StripeError;
};

export type RebootReaderResultType = {
  error?: StripeError;
};

export interface Location {
  displayName?: string;
  id?: string;
  livemode?: boolean;
  address?: Address;
}

export interface Address {
  city?: string;
  country?: string;
  postalCode?: string;
  line1?: string;
  line2?: string;
  state?: string;
}

export type PaymentStatus =
  | 'notReady'
  | 'ready'
  | 'processing'
  | 'waitingForInput';

/**
 * Use these values instead of plain string literals for paymentMethodTypes.
 * String literals matching these values continue to work for backwards
 * compatibility but are deprecated — use the named values instead.
 * @example [PaymentMethodType.CardPresent, PaymentMethodType.InteracPresent]
 */
export const PaymentMethodType = {
  Card: 'card',
  CardPresent: 'cardPresent',
  InteracPresent: 'interacPresent',
  WechatPay: 'wechatPay',
  Affirm: 'affirm',
  PayNow: 'paynow',
  PayPay: 'paypay',
  Klarna: 'klarna',
  Swish: 'swish',
  AlipayPlus: 'alipay_plus',
} as const;

export type PaymentMethodType =
  (typeof PaymentMethodType)[keyof typeof PaymentMethodType];

export interface Charge {
  id: string;
  amount: number;
  amountRefunded: number;
  applicationFee?: string;
  applicationFeeAmount?: number;
  authorizationCode?: string;
  balanceTransaction?: string;
  captured: boolean;
  calculatedStatementDescriptor?: string;
  created?: string;
  currency?: string;
  customer?: string;
  description?: string;
  generatedFrom?: GeneratedFrom;
  livemode: boolean;
  metadata?: Record<string, string>;
  onBehalfOf?: string;
  paid: boolean;
  paymentIntentId?: string;
  paymentMethodDetails?: PaymentMethodDetails;
  receiptEmail?: string;
  receiptNumber?: string;
  receiptUrl?: string;
  refunded: boolean;
  statementDescriptorSuffix?: string;
  status?: string;
}

export type GeneratedFrom = {
  charge?: string;
  paymentMethodDetails?: PaymentMethodDetails;
  setupAttempt?: string;
};

export type CreatePaymentIntentParams = CreatePaymentIntentIOSParams & {
  amount: number;
  currency: string;
  setupFutureUsage?: 'off_session' | 'on_session';
  onBehalfOf?: string;
  transferDataDestination?: string;
  applicationFeeAmount?: number;
  description?: string;
  statementDescriptor?: string;
  statementDescriptorSuffix?: string;
  receiptEmail?: string;
  customer?: string;
  transferGroup?: string;
  metadata?: Record<string, string>;
  paymentMethodOptions?: PaymentMethodOptionsParams;
  captureMethod?: 'automatic' | 'automatic_async' | 'manual';
  offlineBehavior?: 'prefer_online' | 'require_online' | 'force_offline';
  /**
   * Link a persisted Stripe Tax calculation created on your backend.
   * Supply the final amount including tax; this does not calculate tax or
   * change the amount. Tax-linked creation requires an online connection.
   * `force_offline` is rejected. Smart readers require reader software 2.48.0
   * or newer. Preview calculation IDs are not supported.
   */
  hooks?: PaymentIntentHooksParameters;
};

/** Hook inputs supplied when creating a PaymentIntent. */
export type PaymentIntentHooksParameters = {
  inputs?: {
    tax?: {
      /** Persisted Stripe Tax calculation ID (taxcalc_...). */
      calculation: string;
    };
  };
};

export type CreatePaymentIntentIOSParams = {
  /**
   * Prefer using {@link PaymentMethodType} enum values over plain string literals.
   * @remarks String literals continue to work but named values provide better
   * autocomplete and type safety.
   * @example [PaymentMethodType.CardPresent, PaymentMethodType.InteracPresent]
   */
  paymentMethodTypes?: PaymentMethodType[];
};

export type PaymentMethodOptionsParams = {
  requestExtendedAuthorization?: boolean;
  requestIncrementalAuthorizationSupport?: boolean;
  requestedPriority?: string;
  requestPartialAuthorization?: string;
  requestReauthorization?: 'if_available' | 'never';
  captureMethod?: 'manual' | 'manual_preferred' | 'automatic_delayed';
  captureDelayDays?: number;
  requestMulticapture?: 'if_available' | 'never';
  installments?: InstallmentsParameters;
};

export type InstallmentsParameters = {
  enabled?: boolean;
};

export type CardPresentOptions = {
  requestExtendedAuthorization?: boolean;
  requestIncrementalAuthorizationSupport?: boolean;
  requestPartialAuthorization?: string;
  requestReauthorization?: 'if_available' | 'never';
  installments?: InstallmentDetails;
};

export type PaymentMethodOptions = {
  cardPresent?: CardPresentOptions;
};

export type MotoConfiguration = {
  skipCvc?: boolean;
};

export type CollectPaymentMethodParams = {
  paymentIntent: PaymentIntent.Type;
  skipTipping?: boolean;
  skipDonation?: boolean;
  tipEligibleAmount?: number;
  updatePaymentIntent?: boolean;
  customerCancellation?: CustomerCancellation;
  requestDynamicCurrencyConversion?: boolean;
  /**
   * Surcharge disclosure shown to the cardholder during collection. Limited to 94
   * characters; a longer value returns `INVALID_REQUIRED_PARAMETER`.
   */
  surchargeNotice?: string;
  allowRedisplay?: AllowRedisplay;
  motoConfiguration?: MotoConfiguration;
};

export type ConfirmPaymentMethodParams = {
  paymentIntent: PaymentIntent.Type;
  surcharge?: Surcharge;
  returnUrl?: string;
};

export type ProcessPaymentIntentParams = {
  paymentIntent: PaymentIntent.Type;
  skipTipping?: boolean;
  skipDonation?: boolean;
  tipEligibleAmount?: number;
  updatePaymentIntent?: boolean;
  customerCancellation?: CustomerCancellation;
  requestDynamicCurrencyConversion?: boolean;
  /**
   * Surcharge disclosure shown to the cardholder during collection. Limited to 94
   * characters; a longer value returns `INVALID_REQUIRED_PARAMETER`.
   */
  surchargeNotice?: string;
  allowRedisplay?: AllowRedisplay;
  motoConfiguration?: MotoConfiguration;
  surcharge?: Surcharge;
  returnUrl?: string;
};

export type Surcharge = {
  /**
   * The surcharge amount to apply, in the smallest currency unit. Must be greater
   * than 0; otherwise confirmation returns `INVALID_REQUIRED_PARAMETER`.
   */
  amount: number;
  consent?: SurchargeConsent | null;
};

export type SurchargeConsent = {
  /**
   * Additional message shown to the cardholder on the surcharge consent screen.
   * Limited to 220 characters; a longer value returns `INVALID_REQUIRED_PARAMETER`.
   */
  notice?: string;
  collection: SurchargeConsentCollection;
};

export type SurchargeConsentCollection = 'disabled' | 'enabled';

/**
 * How a simulated reader responds when surcharge consent is collected during confirm.
 *
 * Used only when consent collection is `'enabled'`, the surcharge amount is greater
 * than 0, and the simulated reader supports surcharge consent without showing a
 * consent screen. The default is `'accepted'`.
 */
export type SimulatedSurchargeConsentResult = 'accepted' | 'declined' | 'timeout';

export type SurchargeStatus = 'available' | 'unavailable';

export type SurchargeDetails = {
  amount?: number;
  maximumAmount?: number;
  status?: SurchargeStatus;
};

export type CancelPaymentMethodParams = {
  paymentIntent: PaymentIntent.Type;
};

export type ConfirmSetupIntentMethodParams = {
  setupIntent: SetupIntent.Type;
};

export type CancelSetupIntentMethodParams = {
  setupIntent: SetupIntent.Type;
};

export type CollectSetupIntentPaymentMethodParams = {
  allowRedisplay: AllowRedisplay;
  customerCancellation?: CustomerCancellation;
  setupIntent: SetupIntent.Type;
  motoConfiguration?: MotoConfiguration;
  collectionReason?: CollectionReason;
};

export type ProcessSetupIntentParams = {
  setupIntent: SetupIntent.Type;
  allowRedisplay: AllowRedisplay;
  customerCancellation?: CustomerCancellation;
  motoConfiguration?: MotoConfiguration;
  collectionReason?: CollectionReason;
};

export type AllowRedisplay = 'always' | 'limited' | 'unspecified';

export type CollectionReason = 'saveCard' | 'verify';

export type CreateSetupIntentParams = {
  customer?: string;
  description?: string;
  metadata?: Record<string, string>;
  onBehalfOf?: string;
  /**
   * Prefer using {@link PaymentMethodType} enum values over plain string literals.
   * @remarks String literals continue to work but named values provide better
   * autocomplete and type safety.
   * @example [PaymentMethodType.CardPresent, PaymentMethodType.InteracPresent]
   */
  paymentMethodTypes?: PaymentMethodType[];
  usage?: string;
};

export type PaymentIntentResultType =
  | {
    paymentIntent: PaymentIntent.Type;
    error?: undefined;
  }
  | {
    paymentIntent?: undefined;
    error: StripeError;
  };

export type SetupIntentResultType =
  | {
    setupIntent: SetupIntent.Type;
    error?: undefined;
  }
  | {
    setupIntent?: undefined;
    error: StripeError;
  };

export type GetLocationsResultType =
  | {
    locations: Location[];
    hasMore: boolean;
    error?: undefined;
  }
  | {
    locations?: undefined;
    hasMore?: undefined;
    error: StripeError;
  };

export type ClearReaderDisplayResultType = {
  error?: StripeError;
};

export type RefundParamsWithPaymentIntentId = {
  paymentIntentId: string;
  clientSecret: string;
  amount: number;
  currency: string;
  refundApplicationFee?: boolean;
  reverseTransfer?: boolean;
  customerCancellation?: CustomerCancellation;
  metadata?: Record<string, string>;
};

export type RefundParamsWithChargeId = {
  chargeId: string;
  amount: number;
  currency: string;
  refundApplicationFee?: boolean;
  reverseTransfer?: boolean;
  customerCancellation?: CustomerCancellation;
  metadata?: Record<string, string>;
};

export type RefundParams =
  | RefundParamsWithPaymentIntentId
  | RefundParamsWithChargeId;

export type MulticaptureStatus = 'unknown' | 'unavailable' | 'available';
export type OvercaptureStatus = 'unknown' | 'notSupported' | 'supported';
export type ReauthorizationStatus = 'unknown' | 'unavailable' | 'available';

export type CardPresentDetails = {
  last4?: string;
  expMonth: number;
  expYear: number;
  cardholderName?: string;
  funding?: string;
  brand?: string;
  generatedCard?: string;
  receipt?: ReceiptDetails;
  emvAuthData?: string;
  country?: string;
  preferredLocales?: string[];
  issuer?: string;
  iin?: string;
  network?: string;
  readMethod?: string;
  description?: string;
  wallet?: Wallet;
  location?: string;
  reader?: string;
  multicaptureStatus?: MulticaptureStatus;
  overcaptureStatus?: OvercaptureStatus;
  reauthorizationStatus?: ReauthorizationStatus;
  captureBefore?: string;
  reauthorizeBefore?: string;
  paymentAccountReference?: string;
};

export type Networks = {
  available?: string[];
  preferred?: string;
};

export type PaymentMethodCardPresentDetails = {
  brand?: string;
  brandProduct?: string;
  cardholderName?: string;
  country?: string;
  description?: string;
  expMonth?: number;
  expYear?: number;
  funding?: string;
  iin?: string;
  issuer?: string;
  last4?: string;
  networks?: Networks;
  paymentAccountReference?: string;
  preferredLocales?: string[];
  readMethod?: string;
  wallet?: Wallet;
};

export type InstallmentDetails = {
  enabled?: boolean;
  availablePlans: InstallmentPlanDetails[];
  plan?: InstallmentPlanDetails;
};

export const InstallmentPlanType = {
  FixedCount: 'fixed_count',
  Bonus: 'bonus',
  Revolving: 'revolving',
} as const;

export type InstallmentPlanType =
  (typeof InstallmentPlanType)[keyof typeof InstallmentPlanType];

export const InstallmentPlanInterval = {
  Month: 'month',
} as const;

export type InstallmentPlanInterval =
  (typeof InstallmentPlanInterval)[keyof typeof InstallmentPlanInterval];

export type InstallmentPlanDetails = {
  type: InstallmentPlanType;
  count?: number;
  interval?: InstallmentPlanInterval;
};

export type WechatPayDetails = {
  location?: string;
  reader?: string;
  transactionId?: string;
};

export type AffirmDetails = {
  location?: string;
  reader?: string;
  transactionId?: string;
};

export type PaynowDetails = {
  location?: string;
  reader?: string;
  reference?: string;
};

export type PaypayDetails = {
  location?: string;
  reader?: string;
  reference?: string;
};

export type KlarnaDetails = {
  location?: string;
  reader?: string;
};

export type SwishDetails = {
  location?: string;
  reader?: string;
};

export type AlipayPlusDetails = {
  location?: string;
  reader?: string;
};

export type ReceiptDetails = {
  accountType?: string;
  applicationCryptogram?: string;
  applicationPreferredName?: string;
  authorizationCode?: string;
  authorizationResponseCode?: string;
  cvm?: string;
  dedicatedFileName?: string;
  terminalVerificationResult?: string;
  transactionStatusInformation?: string;
};

export type Wallet = {
  type?: string;
};

export type PaymentMethodDetails = {
  type: string;
  cardPresentDetails?: CardPresentDetails;
  interacPresentDetails?: CardPresentDetails;
  wechatPayDetails?: WechatPayDetails;
  affirmDetails?: AffirmDetails;
  paynowDetails?: PaynowDetails;
  paypayDetails?: PaypayDetails;
  klarnaDetails?: KlarnaDetails;
  swishDetails?: SwishDetails;
  alipayPlusDetails?: AlipayPlusDetails;
  cardDetails?: CardDetails;
};

export type CardDetails = {
  brand?: string;
  country?: string;
  expMonth?: number;
  expYear?: number;
  funding?: string;
  generatedFrom?: GeneratedFrom;
  last4?: string;
  authorizationCode?: string;
};

export type ProcessRefundResultType =
  | {
      refund: Refund.Props;
      error?: undefined;
    }
  | {
      refund?: undefined;
      error: StripeError;
    };

export type OfflineStatusDetails = {
  networkStatus: 'online' | 'offline' | 'unknown';
  offlinePaymentsCount: number;
  offlinePaymentAmountsByCurrency: { [key: string]: number };
};

export type OfflineStatus = {
  sdk: OfflineStatusDetails;
  reader?: OfflineStatusDetails;
};

/** The connected reader, or null when no reader is connected. */
export type GetConnectedReaderType = Reader.Type | null;

export type ReaderEvent = 'cardInserted' | 'cardRemoved';

export type ConnectionStatus =
  | 'notConnected'
  | 'connecting'
  | 'connected'
  | 'discovering'
  | 'reconnecting';

/**
 * @ignore
 */
export type EventResult<T> = {
  result: T;
};

export type UserCallbacks = {
  onUpdateDiscoveredReaders?(readers: Reader.Type[]): void;
  onFinishDiscoveringReaders?(error?: StripeError): void;
  onDidReportAvailableUpdate?(update: Reader.SoftwareUpdate): void;
  onDidUpdateRequirementsAvailable?(
    requirements: Reader.TapToPayUpdateRequirement[]
  ): void;
  /**
   * Called when a reader software update starts.
   *
   * On iOS, `reader` is the snapshot supplied by the native update callback. It
   * can include the current software version before `connectReader` completes.
   * Receiving it does not mean the reader is connected. Android currently does
   * not supply this argument.
   */
  onDidStartInstallingUpdate?(
    update: Reader.SoftwareUpdate,
    reader?: Reader.Type
  ): void;
  onDidReportReaderSoftwareUpdateProgress?(progress: number): void;
  onDidFinishInstallingUpdate?(
    update?: Reader.SoftwareUpdate,
    error?: StripeError
  ): void;

  onDidRequestReaderInput?(input: Reader.InputOptions[]): void;
  onDidRequestReaderDisplayMessage?(message: Reader.DisplayMessage): void;

  onDidChangeConnectionStatus?(status: ConnectionStatus): void;
  onDidChangePaymentStatus?(status: PaymentStatus): void;

  onDidStartReaderReconnect?(
    reader: Reader.Type,
    reason: Reader.DisconnectReason
  ): void;
  onDidSucceedReaderReconnect?(reader: Reader.Type): void;
  onDidFailReaderReconnect?(reader: Reader.Type): void;

  onDidChangeOfflineStatus?(status: OfflineStatus): void;
  onDidForwardPaymentIntent?(
    paymentIntent: PaymentIntent.Type,
    error?: StripeError
  ): void;
  /** Android only: the native iOS SDK does not support offline SetupIntents. */
  onDidForwardSetupIntent?(
    setupIntent: SetupIntent.Type,
    error?: StripeError
  ): void;
  onDidForwardingFailure?(error: StripeError): void;

  onDidDisconnect?(reason: Reader.DisconnectReason): void;

  onDidUpdateBatteryLevel?(result: Reader.BatteryLevel): void;
  onDidReportLowBatteryWarning?(): void;
  onDidReportReaderEvent?(event: ReaderEvent): void;

  onDidAcceptTermsOfService?(): void;
};

export namespace PaymentMethod {
  export type Type = {
    type: PaymentMethodType;
    id: string;
    customer?: string;
    interacPresentDetails?: PaymentMethodCardPresentDetails;
    cardPresentDetails?: PaymentMethodCardPresentDetails;
    wechatPayDetails?: WechatPayDetails;
    affirmDetails?: AffirmDetails;
    paynowDetails?: PaynowDetails;
    paypayDetails?: PaypayDetails;
    klarnaDetails?: KlarnaDetails;
    swishDetails?: SwishDetails;
    alipayPlusDetails?: AlipayPlusDetails;
    cardDetails?: CardDetails;
    livemode: boolean;
    metadata?: Record<string, string>;
  };
}

export type PaymentMethodResultType =
  | {
    paymentMethod?: PaymentMethod.Type;
    error: undefined;
  }
  | {
    paymentMethod: undefined;
    error: StripeError;
  };

export interface ICollectInputsParameters {
  inputs: Array<IInput>;
}

export enum FormType {
  SELECTION = 'selection',
  SIGNATURE = 'signature',
  PHONE = 'phone',
  EMAIL = 'email',
  NUMERIC = 'numeric',
  TEXT = 'text',
}

export interface IInput {
  formType: FormType;
  required?: boolean | null;
  title: string;
  description?: string | null;
  toggles?: IToggle[] | null;
  skipButtonText?: string | null;
  submitButtonText?: string | null;
  selectionButtons?: ISelectionButton[];
}

export type ICollectInputsResults =
  | {
    collectInputResults?: ICollectInputsResult[];
    error?: undefined;
  }
  | {
    collectInputResults?: undefined;
    error: StripeError;
  };

export interface ICollectInputsResult {
  skipped: boolean;
  formType: FormType;
  toggles: ToggleResult[];
}

// Contains data collected from a selection form
export interface SelectionResult extends ICollectInputsResult {
  // selected button. Null if the form was skipped.
  selection?: string | null;
  selectionId?: string | null;
}

// Contains data collected from a signature form
export interface SignatureResult extends ICollectInputsResult {
  // signature in svg format. Null if the form was skipped.
  signatureSvg?: string | null;
}

// Contains data collected from a phone form
export interface PhoneResult extends ICollectInputsResult {
  // the submitted phone number in E.164 format. Null if the form was skipped.
  phone?: string | null;
}

// Contains data collected from an email form
export interface EmailResult extends ICollectInputsResult {
  // the submitted email. Null if the form was skipped.
  email?: string | null;
}

// Contains data collected from a text form
export interface TextResult extends ICollectInputsResult {
  // the submitted text. Null if the form was skipped.
  text?: string | null;
}

// Contains data collected from an email form
export interface NumericResult extends ICollectInputsResult {
  // the submitted number as a string. Null if the form was skipped.
  numericString?: string | null;
}

export interface ISelectionButton {
  style: SelectionButtonStyle;
  text: string;
  id: string;
}

export enum SelectionButtonStyle {
  PRIMARY = 'primary',
  SECONDARY = 'secondary',
}

export interface IToggle {
  title?: string | null;
  description?: string | null;
  defaultValue: ToggleValue;
}

export enum ToggleValue {
  ENABLED = 'enabled',
  DISABLED = 'disabled',
}

export enum ToggleResult {
  ENABLED = 'enabled',
  DISABLED = 'disabled',
  SKIPPED = 'skipped',
}

export type OfflineDetails = {
  storedAtMs?: string;
  requiresUpload: boolean;
  cardPresentDetails?: OfflineCardPresentDetails;
  amountDetails?: AmountDetails;
};

export type OfflineCardPresentDetails = {
  brand?: string;
  cardholderName?: string;
  expMonth: number;
  expYear: number;
  last4?: string;
  readMethod?: string;
  receiptDetails?: ReceiptDetails;
};

export type AmountDetails = {
  tip?: Amount;
  donation?: Amount;
  surcharge?: SurchargeDetails;
};

export type Amount = {
  amount?: number;
};

export type CollectedData = {
  stripeId?: string;
  nfcUid?: string;
  created: string;
  livemode: boolean;
};

export interface CollectDataParams {
  collectDataType: CollectDataType;
  customerCancellation?: CustomerCancellation;
}

export enum CollectDataType {
  MAGSTRIPE = 'magstripe',
  NFC_UID = 'nfcUid',
}

export type CollectDataResultType =
  | {
    collectedData?: CollectedData;
    error?: undefined;
  }
  | {
    collectedData?: undefined;
    error: StripeError;
  };

export type CustomerCancellation =
  | 'enableIfAvailable'
  | 'disableIfAvailable';

export type TapToPayUxConfiguration = {
  tapZone?: TapZone;
  theme?: DarkMode;
  colorScheme?: Colors;
};

export type TapZone =
  | TapZoneDefault
  | TapZoneAbove
  | TapZoneBelow
  | TapZoneFront
  | TapZoneBehind
  | TapZoneLeft
  | TapZoneRight;

export type TapZoneDefault = {
  indicator: 'default';
};

export type TapZoneAbove = {
  indicator: 'above';
  bias?: number;
};

export type TapZoneBelow = {
  indicator: 'below';
  bias?: number;
};

export type TapZoneFront = {
  indicator: 'front';
} & ({ xBias: number; yBias: number } | { xBias?: never; yBias?: never });

export type TapZoneBehind = {
  indicator: 'behind';
} & ({ xBias: number; yBias: number } | { xBias?: never; yBias?: never });

export type TapZoneLeft = {
  indicator: 'left';
  bias?: number;
};

export type TapZoneRight = {
  indicator: 'right';
  bias?: number;
};

export type Colors = {
  primary?: string;
  success?: string;
  error?: string;
};

export enum DarkMode {
  DARK = 'dark',
  LIGHT = 'light',
  SYSTEM = 'system',
}

/**
 * Content for a print operation.
 *
 * Supported content:
 * - Image (JPEG/PNG) encoded as a base64 string or 'data:' URI scheme.
 */
export type PrintContent = string;
