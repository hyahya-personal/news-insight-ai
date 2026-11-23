import axios from 'axios'; import type {Analysis,Article,PageResult} from '../types';
export const api=axios.create({baseURL:import.meta.env.VITE_API_BASE_URL||'http://localhost:8080/api/v1',timeout:30000});
export const searchNews=async(q:string,page=0,from?:string)=> (await api.get<{articles:Article[];page:number;pageSize:number;totalResults:number}>('/news/search',{params:{q,page,pageSize:10,from}})).data;
export const analyze=async(article:Article)=> (await api.post<Analysis>('/analyses',{articleUrl:article.url,title:article.title,description:article.description,source:article.source,author:article.author,imageUrl:article.imageUrl,publishedAt:article.publishedAt})).data;
export const listAnalyses=async(params:Record<string,string|number|undefined>)=>(await api.get<PageResult<Analysis>>('/analyses',{params})).data;
export const getAnalysis=async(id:string)=>(await api.get<Analysis>(`/analyses/${id}`)).data;
export const deleteAnalysis=async(id:string)=>api.delete(`/analyses/${id}`);
