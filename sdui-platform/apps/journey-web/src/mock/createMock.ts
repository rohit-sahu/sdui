import { createMockApiClient, type ScreenDef } from '@sdui/react';
import personalDetails from './personal-details.json';
import review from './review.json';

export function createMock() {
    return createMockApiClient([personalDetails, review] as unknown as ScreenDef[], {
        states: ({ country }) => country === 'IN'
            ? [{ value: 'KA', label: 'Karnataka' }, { value: 'MH', label: 'Maharashtra' }]
            : [{ value: 'CA', label: 'California' }],
    });
}