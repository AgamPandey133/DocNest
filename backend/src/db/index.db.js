import mongoose from "mongoose";
import logger from '../utils/logger.js';
import { DB_NAME } from '../constants.js';

const connectDB = async () => {
  try {
    const uri = process.env.MONGODB_URI || 'mongodb://127.0.0.1:27017';
    const dbName = process.env.DB_NAME || DB_NAME;
    const connectionInstance = await mongoose.connect(uri, { dbName });
    logger.info('MongoDB connected successfully', {
      host: connectionInstance.connection.host,
      name: connectionInstance.connection.name
    });
    
    return connectionInstance;
  } catch (error) {
    logger.error('Database connection failed', {
      error: error.message,
      stack: error.stack
    });
    process.exit(1);
  }
};

export default connectDB;