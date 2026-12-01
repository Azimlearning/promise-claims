import { Role } from '../core/api-types';

export type Picture = 'promises' | 'work' | 'control';

export interface Slide {
  title: string;
  text: string;
  picture: Picture;
}

/** target is the data-tour name of a real control on the page. */
export interface TourStop {
  target: string;
  title: string;
  text: string;
}

const WHAT: Slide = {
  picture: 'promises',
  title: 'Every promise, in the open',
  text: 'Promise shows who owes what, to whom, and by when, on every claim.',
};

const REPLAY: TourStop = { target: 'replay', title: 'Seen it already?', text: 'You can play this introduction again from here.' };

export const SLIDES: Record<Role, Slide[]> = {
  CLAIMANT: [
    WHAT,
    { picture: 'work', title: 'Report and follow your claim', text: 'Report an incident, then see what we owe you and what we need from you, each with a date.' },
    { picture: 'control', title: 'You decide', text: 'You accept or decline any offer, and you can withdraw your claim before you accept.' },
  ],
  OFFICER: [
    WHAT,
    { picture: 'work', title: 'Work the claim that is due next', text: 'Take the claims suggested to you, ask for what is missing, set the reserve and make an offer.' },
    { picture: 'control', title: 'Suggestions, not orders', text: 'You may decline a suggestion and say why. A deadline that is missed stays on record.' },
  ],
  MANAGER: [
    WHAT,
    { picture: 'work', title: 'See what is at risk', text: 'Follow deadlines, workload and money still owed, and move work between officers.' },
    { picture: 'control', title: 'You have the final say', text: 'An amount above an officer’s limit waits for a manager before it takes effect.' },
  ],
};

export const STOPS: Record<Role, TourStop[]> = {
  CLAIMANT: [
    { target: 'nav-claims', title: 'My claims', text: 'Everything you have reported, with where it stands.' },
    { target: 'report', title: 'Report a claim', text: 'Tell us about a new incident here.' },
    REPLAY,
  ],
  OFFICER: [
    { target: 'nav-queue', title: 'Your queue', text: 'Your work, ordered by the promise that is due next.' },
    { target: 'queue-SUGGESTED', title: 'Suggested for you', text: 'Claims picked for you appear here with the reasons.' },
    { target: 'refresh', title: 'Refresh', text: 'Fetch new claims and suggestions.' },
    REPLAY,
  ],
  MANAGER: [
    { target: 'nav-approvals', title: 'Approvals', text: 'Amounts above an officer’s limit wait here for your decision.' },
    { target: 'nav-market-claims', title: 'Claims', text: 'Every claim in your market, and where you reassign one.' },
    { target: 'nav-figures', title: 'Figures', text: 'Workload, promises at risk and money still owed.' },
    REPLAY,
  ],
};
