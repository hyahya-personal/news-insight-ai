export type Article={title:string;description:string;url:string;imageUrl?:string|null;source?:string|null;author?:string|null;publishedAt?:string|null};
export type Summary={executiveSummary:string;keyTakeaways:string[];category:string;entities:string[]};
export type Sentiment={label:'POSITIVE'|'NEGATIVE'|'NEUTRAL';confidence:number;scores:{positive:number;negative:number;neutral:number};explanation:string;keyFactors:string[]};
export type Analysis=Article&{id:string;articleUrl:string;content:string;contentSource:string;analyzedAt:string;summary:Summary;sentiment:Sentiment};
export type PageResult<T>={content:T[];totalElements:number;totalPages:number;number:number;size:number};
